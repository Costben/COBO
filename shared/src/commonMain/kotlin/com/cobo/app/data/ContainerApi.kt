package com.cobo.app.data

import com.cobo.app.platform.putIfAbsent

import com.cobo.app.json.JSONArray
import com.cobo.app.json.JSONObject
import com.cobo.app.platform.currentTimeMillis
import com.cobo.app.platform.logDebug
import com.cobo.app.platform.md5Hex
import kotlin.concurrent.Volatile

/**
 * 微博客户端容器协议通道（`https://api.weibo.cn/2/`）。
 *
 * 默认采用微博 Android `16.12.2`（`from=10GC295010`，`v3` 签名），并按账号 `clientFrom`
 * 无感兼容存量 `11.6.3`（`from=10B6395010`，`v1` 签名）会话；
 * 所有客户端登录账号（`LOGIN_TYPE_CLIENT`）的业务读/写请求优先走这一层：
 * 用 `gsid` + `s` + `i` + `aid` + `cum` 签名认证，不依赖 `m.weibo.cn` 或 `weibo.com`
 * 的网页 `SUB` Cookie，因此网页侧会话被风控/踢出时仍可稳定使用。
 */
object ContainerApi {

    val AUTH_ERRNOS = setOf("-100", "21327", "21315", "21301", "50113002")

    /** 微博 16.12.2 `POST /2/searchall`（`searchv3.flow.e`）要求移入 POST 表单体的参数键。 */
    internal val SEARCHALL_V16_POST_KEYS = setOf(
        "extparam",
        "lcardid",
        "fid",
        "containerid",
        "source_code",
        "fromlog",
        "flowId",
    )

    private const val SHARE_SOURCE = "7501641714"
    private const val PIC_DISCOVERY_TTL_MS = 180_000L
    private const val DEFAULT_CHUNK_BYTES = 4096 * 1024

    data class UploadedMedia(
        val fid: String,
        val md5: String = "",
        val bypass: String = "unistore.image",
        val subtype: String = "",
        val videoFid: String = "",
    ) {
        val isLivePhoto: Boolean
            get() = subtype.isNotBlank() && videoFid.isNotBlank()
    }

    internal data class PicDiscovery(
        val initUrl: String,
        val uploadUrl: String,
        val bypass: String,
    )

    internal data class MediaDiscovery(
        val pic: PicDiscovery,
        val livePhoto: PicDiscovery?,
    )

    internal sealed interface PicUploadInit {
        val chunkBytes: Int
        val auth: String

        data class Mss(
            val uploadId: String,
            val mediaId: String,
            val uploadProtocol: String,
            val uploadUrl: String,
            override val chunkBytes: Int,
            override val auth: String,
        ) : PicUploadInit

        data class Legacy(
            val fileToken: String,
            val urlTag: String,
            val uploadUrl: String,
            override val chunkBytes: Int,
            override val auth: String,
        ) : PicUploadInit
    }

    private data class MediaDiscoveryCache(
        val uid: String,
        val fetchedAtMs: Long,
        val info: MediaDiscovery,
    )

    @Volatile
    private var mediaDiscoveryCache: MediaDiscoveryCache? = null

    internal fun buildQuery(
        path: String,
        uid: String,
        gsid: String,
        aid: String,
        extra: Map<String, String?>,
        protocol: WeiboClientProtocol = WeiboClientProtocol.V16,
        uaOverride: PublishClientUa? = null,
    ): LinkedHashMap<String, String?> {
        val query = linkedMapOf<String, String?>()
        ClientLogin.putCommonParams(query, protocol, uaOverride = uaOverride?.uaParam)
        query["s"] = ClientLogin.signInfo(uid, protocol.from)
        val iVal = ClientLogin.iValue()
        if (iVal.isNotBlank()) query["i"] = iVal
        query["gsid"] = gsid
        extra.forEach { (k, v) -> if (v != null) query[k] = v }
        ClientLogin.signQuery(path, query, aid)
        return query
    }

    internal fun buildBodyParts(
        uid: String,
        gsid: String,
        extra: Map<String, String> = emptyMap(),
        protocol: WeiboClientProtocol = WeiboClientProtocol.V16,
        uaOverride: PublishClientUa? = null,
    ): LinkedHashMap<String, String> {
        val common = linkedMapOf<String, String?>()
        ClientLogin.putCommonParams(common, protocol, uaOverride = uaOverride?.uaParam)
        val parts = linkedMapOf<String, String>()
        common.forEach { (k, v) -> if (v != null) parts[k] = v }
        parts["s"] = ClientLogin.signInfo(uid, protocol.from)
        parts["gsid"] = gsid
        extra.forEach { (k, v) -> parts[k] = v }
        return parts
    }

    /**
     * 将 `searchall` 的参数按 16.12.2 官方协议（`com.sina.weibo.search.searchv3.flow.e`）
     * 拆分为 `(queryExtra, postForm)`：`containerid`/`extparam`/`flowId` 等移入 POST 表单体。
     */
    internal fun splitSearchAllV16Params(
        extra: Map<String, String?>,
    ): Pair<LinkedHashMap<String, String?>, LinkedHashMap<String, String>> {
        val queryExtra = LinkedHashMap<String, String?>()
        val form = LinkedHashMap<String, String>()
        extra.forEach { (k, v) ->
            if (v == null) return@forEach
            if (k in SEARCHALL_V16_POST_KEYS) {
                form[k] = v
            } else {
                queryExtra[k] = v
            }
        }
        val cid = form["containerid"].orEmpty()
        if (cid.isNotBlank() && !form.containsKey("flowId")) {
            form["flowId"] = cid
        }
        return queryExtra to form
    }

    /** 识别 16.12.2 `searchall` 的服务端熔断（`mi/mi_fuse.json`）、空兜底网关缓存（`q=gateway_cache`）或空对象响应（`{}`）。 */
    internal fun isSearchAllFusedOrGatewayCache(root: JSONObject): Boolean {
        if (root.length() == 0) return true
        val action = root.str("action")
        val msg = root.str("msg")
        if (action.contains("mi_fuse", ignoreCase = true) ||
            (action.isNotBlank() && msg.equals("inner error!", ignoreCase = true))
        ) {
            return true
        }
        val pageCid = root.optJSONObject("pageData")?.str("containerid").orEmpty()
        if (pageCid.contains("q=gateway_cache", ignoreCase = true)) {
            return true
        }
        return false
    }

    internal fun hasSearchResults(root: JSONObject): Boolean {
        val cards = root.optJSONArray("cards")
        if (cards != null && cards.length() > 0) return true
        val items = root.optJSONArray("items")
        if (items != null && items.length() > 0) return true
        return false
    }

    internal fun checkSuccess(root: JSONObject): JSONObject {
        val errno = ClientLogin.errorCode(root)
        if (errno != null) {
            val msg = ClientLogin.errorMessage(root)
            val verifyUrl = extractVerifyUrlFromJson(root, errno, msg)
            throw ApiException(msg, errno, verifyUrl = verifyUrl)
        }
        if (root.has("ok") && root.optInt("ok", 1) != 1) {
            val msg = ClientLogin.errorMessage(root)
            val verifyUrl = extractVerifyUrlFromJson(root, null, msg)
            throw ApiException(msg, verifyUrl = verifyUrl)
        }
        return root
    }

    private fun checkResponseSuccess(resp: Api.ContainerResponse, path: String): JSONObject {
        if (resp.httpCode !in 200..299 &&
            ClientLogin.errorCode(resp.json) == null &&
            (!resp.json.has("ok") || resp.json.optInt("ok", 1) != 1)
        ) {
            throw ApiHttpException(
                code = resp.httpCode,
                body = resp.json.toString(),
                url = "https://api.weibo.cn/2/$path",
                channel = "客户端",
            )
        }
        return checkSuccess(resp.json)
    }

    suspend fun get(
        path: String,
        uid: String,
        gsid: String,
        aid: String = "",
        extra: Map<String, String?> = emptyMap(),
        clientFrom: String = ClientLogin.FROM,
    ): JSONObject {
        val protocol = WeiboClientProtocol.forFrom(clientFrom)
        val resolvedAid = aid.ifBlank { ClientLogin.ensureAid(protocol) }
        val query = buildQuery(path, uid, gsid, resolvedAid, extra, protocol)
        val resp = Api.containerGetShare(
            path = path,
            query = query,
            headers = ClientLogin.validatorHeaders(uid),
            ua = Api.clientHeaderUa(protocol),
        )
        ClientLogin.recordValidator(resp.xValidator)
        return checkResponseSuccess(resp, path)
    }

    /**
     * 发起客户端搜索请求（`searchall`）：
     * - 16.12.2（`10GC295010`）：按官方 `searchv3` 走 `POST /2/searchall` 并将 `containerid` 等移入 POST 表单体；
     *   若命中服务端熔断、`gateway_cache` 空兜底或非综合搜索（`type=3/38/63/64/98/92`）返回空对象 `{}`，
     *   先在同套 16.12.2 凭据下自动回退至 `GET /2/page`（综合/用户/话题/视频/超话/地点首尾页均可正常返回）；
     *   若 `page` 首页仍无结果（如图片搜索 `type=63`）则抛出可回落的 `errno="432"` 交由网页端兜底；
     * - 旧版 11.6.3（`10B6395010`）：沿用 `GET /2/searchall`。
     */
    suspend fun searchAll(
        uid: String,
        gsid: String,
        aid: String = "",
        extra: Map<String, String?> = emptyMap(),
        clientFrom: String = ClientLogin.FROM,
    ): JSONObject {
        val protocol = WeiboClientProtocol.forFrom(clientFrom)
        if (!protocol.isV16) {
            return get("searchall", uid, gsid, aid, extra, clientFrom = protocol.from)
        }
        val (queryExtra, form) = splitSearchAllV16Params(extra)
        val root = post(
            path = "searchall",
            uid = uid,
            gsid = gsid,
            aid = aid,
            form = form,
            queryExtra = queryExtra,
            clientFrom = protocol.from,
        )
        if (!isSearchAllFusedOrGatewayCache(root)) {
            return root
        }
        val pageRoot = runCatching {
            get("page", uid, gsid, aid, extra, clientFrom = protocol.from)
        }.getOrNull()
        val reqPage = extra["page"]?.trim()?.toIntOrNull() ?: 1
        if (pageRoot != null && (hasSearchResults(pageRoot) || (reqPage > 1 && pageRoot.length() > 0))) {
            return pageRoot
        }
        throw ApiException("新版搜索通道受限，已自动回落", errno = "432")
    }

    /**
     * 请求仅对 16.12.2 放行的公开容器（如 `cardlist?containerid=232992`）：
     * 若当前账号已是 16.12.2 会话则直接复用；否则自动使用可缓存的 16.12.2 访客会话拉取。
     */
    suspend fun getV16Public(
        path: String,
        extra: Map<String, String?> = emptyMap(),
        uid: String = "",
        gsid: String = "",
        aid: String = "",
        clientFrom: String = "",
    ): JSONObject {
        val sessionProtocol = if (uid.isNotBlank() && gsid.isNotBlank()) {
            WeiboClientProtocol.resolveSessionProtocol(clientFrom)
        } else {
            null
        }
        if (sessionProtocol?.isV16 == true) {
            return get(path, uid, gsid, aid, extra, clientFrom = sessionProtocol.from)
        }
        val visitor = ClientLogin.ensureV16Visitor()
        return try {
            get(path, visitor.uid, visitor.gsid, visitor.aid, extra, clientFrom = ClientLogin.FROM)
        } catch (e: ApiException) {
            if (e.errno !in AUTH_ERRNOS && e.errno != "-105") throw e
            val refreshed = ClientLogin.ensureV16Visitor(forceRefresh = true)
            get(path, refreshed.uid, refreshed.gsid, refreshed.aid, extra, clientFrom = ClientLogin.FROM)
        }
    }

    suspend fun getRaw(
        path: String,
        uid: String,
        gsid: String,
        aid: String = "",
        extra: Map<String, String?> = emptyMap(),
        clientFrom: String = ClientLogin.FROM,
    ): String {
        val protocol = WeiboClientProtocol.forFrom(clientFrom)
        val resolvedAid = aid.ifBlank { ClientLogin.ensureAid(protocol) }
        val query = buildQuery(path, uid, gsid, resolvedAid, extra, protocol)
        val (text, validator) = Api.containerGetRawShare(
            path = path,
            query = query,
            headers = ClientLogin.validatorHeaders(uid),
            ua = Api.clientHeaderUa(protocol),
        )
        ClientLogin.recordValidator(validator)
        return text
    }

    suspend fun post(
        path: String,
        uid: String,
        gsid: String,
        aid: String = "",
        form: Map<String, String> = emptyMap(),
        queryExtra: Map<String, String?> = emptyMap(),
        clientFrom: String = ClientLogin.FROM,
        uaOverride: PublishClientUa? = null,
    ): JSONObject {
        val protocol = WeiboClientProtocol.forFrom(clientFrom)
        val resolvedAid = aid.ifBlank { ClientLogin.ensureAid(protocol) }
        val query = buildQuery(path, uid, gsid, resolvedAid, queryExtra, protocol, uaOverride = uaOverride)
        val resp = Api.containerPostShare(
            path = path,
            query = query,
            form = form,
            headers = ClientLogin.validatorHeaders(uid),
            ua = uaOverride?.headerUa?.takeIf { it.isNotBlank() } ?: Api.clientHeaderUa(protocol),
        )
        ClientLogin.recordValidator(resp.xValidator)
        return checkResponseSuccess(resp, path)
    }

    suspend fun postMultipart(
        path: String,
        uid: String,
        gsid: String,
        aid: String = "",
        parts: Map<String, String> = emptyMap(),
        queryExtra: Map<String, String?> = emptyMap(),
        includeAuthInBody: Boolean = true,
        clientFrom: String = ClientLogin.FROM,
        uaOverride: PublishClientUa? = null,
    ): JSONObject {
        val protocol = WeiboClientProtocol.forFrom(clientFrom)
        val resolvedAid = aid.ifBlank { ClientLogin.ensureAid(protocol) }
        val query = buildQuery(path, uid, gsid, resolvedAid, queryExtra, protocol, uaOverride = uaOverride)
        val body = if (includeAuthInBody) {
            buildBodyParts(uid, gsid, parts, protocol, uaOverride = uaOverride)
        } else {
            parts
        }
        val resp = Api.containerPostShare(
            path = path,
            query = query,
            form = body,
            headers = ClientLogin.validatorHeaders(uid),
            ua = uaOverride?.headerUa?.takeIf { it.isNotBlank() } ?: Api.clientHeaderUa(protocol),
            multipart = true,
        )
        ClientLogin.recordValidator(resp.xValidator)
        return checkResponseSuccess(resp, path)
    }

    suspend fun postFileMultipart(
        path: String,
        uid: String,
        gsid: String,
        aid: String = "",
        parts: Map<String, String> = emptyMap(),
        fileField: String,
        fileName: String,
        bytes: ByteArray,
        mimeType: String = "image/jpeg",
        queryExtra: Map<String, String?> = emptyMap(),
        includeAuthInBody: Boolean = true,
        clientFrom: String = ClientLogin.FROM,
    ): JSONObject {
        val protocol = WeiboClientProtocol.forFrom(clientFrom)
        val resolvedAid = aid.ifBlank { ClientLogin.ensureAid(protocol) }
        val query = buildQuery(path, uid, gsid, resolvedAid, queryExtra, protocol)
        val body = if (includeAuthInBody) buildBodyParts(uid, gsid, parts, protocol) else parts
        val resp = Api.containerPostFileShare(
            path = path,
            query = query,
            form = body,
            fileField = fileField,
            fileName = fileName,
            bytes = bytes,
            mimeType = mimeType,
            headers = ClientLogin.validatorHeaders(uid),
            ua = Api.clientHeaderUa(protocol),
        )
        ClientLogin.recordValidator(resp.xValidator)
        return checkResponseSuccess(resp, path)
    }

    /** 上传并更换头像：走客户端容器通道 `account/avatar_upload`。 */
    suspend fun uploadAvatar(
        uid: String,
        gsid: String,
        aid: String = "",
        bytes: ByteArray,
        fileName: String = "avatar.jpg",
        mimeType: String = "image/jpeg",
        cropWidth: Int = 720,
        clientFrom: String = ClientLogin.FROM,
    ): JSONObject {
        if (bytes.isEmpty()) throw ApiException("图片内容为空")
        val parts = mapOf(
            "trim_x" to "0",
            "trim_y" to "0",
            "trim_width" to cropWidth.coerceAtLeast(1).toString(),
        )
        return try {
            postFileMultipart(
                path = "account/avatar_upload",
                uid = uid,
                gsid = gsid,
                aid = aid,
                parts = parts,
                fileField = "avatar",
                fileName = fileName,
                bytes = bytes,
                mimeType = mimeType,
                clientFrom = clientFrom,
            )
        } catch (e: ApiException) {
            val msg = e.message.orEmpty()
            val retryWithImageField = e.errno in setOf("10008", "20002", "20003") ||
                msg.contains("image", ignoreCase = true) ||
                msg.contains("参数")
            if (!retryWithImageField) throw e
            postFileMultipart(
                path = "account/avatar_upload",
                uid = uid,
                gsid = gsid,
                aid = aid,
                parts = parts,
                fileField = "image",
                fileName = fileName,
                bytes = bytes,
                mimeType = mimeType,
                clientFrom = clientFrom,
            )
        }
    }

    /** 更新昵称 / 个人简介：走客户端容器通道 `users/update`。 */
    suspend fun updateProfileBasic(
        uid: String,
        gsid: String,
        aid: String = "",
        screenName: String? = null,
        description: String? = null,
        clientFrom: String = ClientLogin.FROM,
    ): JSONObject {
        val form = LinkedHashMap<String, String>()
        if (screenName != null) form["screen_name"] = screenName
        if (description != null) form["description"] = description
        if (form.isEmpty()) throw ApiException("没有需要修改的资料")
        return post(
            path = "users/update",
            uid = uid,
            gsid = gsid,
            aid = aid,
            form = form,
            clientFrom = clientFrom,
        )
    }

    data class ProfileCoverItem(
        val pid: String,
        val url: String,
        val thumbnail: String = "",
    )

    internal fun parseProfileCovers(root: JSONObject): List<ProfileCoverItem> {
        val arr = root.optJSONArray("covers")
            ?: root.optJSONObject("data")?.optJSONArray("covers")
            ?: return emptyList()
        val out = ArrayList<ProfileCoverItem>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val pid = obj.str("pid").trim()
            val rawCover = obj.str("cover").ifBlank { obj.str("cover_thumbnails") }.trim()
            val url = coverUrls(rawCover).firstOrNull().orEmpty().ifBlank { rawCover }
            val thumb = obj.str("cover_thumbnails").trim().ifBlank { url }
            if (url.isNotBlank()) {
                out.add(ProfileCoverItem(pid = pid, url = url, thumbnail = thumb))
            }
        }
        return out
    }

    /** 校验多封面接口返回：除通用 `errno`/`error_code`/`ok` 外，官方 `MultCoverElementList` 也会通过 `code` 返回失败。 */
    private fun checkCoversResponse(root: JSONObject): JSONObject {
        checkSuccess(root)
        if (root.has("code")) {
            val codeRaw = root.optString("code").trim()
            val codeInt = codeRaw.toIntOrNull()
            if (codeInt != null && codeInt != 0 && codeInt != 1 && codeInt != 100000) {
                val msg = root.optString("msg")
                    .ifBlank { root.optString("errmsg") }
                    .ifBlank { root.optString("message") }
                    .ifBlank { "背景图设置失败（$codeRaw）" }
                throw ApiException(msg, codeRaw)
            }
        }
        return root
    }

    /** 拉取当前账号已上传的全部主页背景图及对应 `pid`（官方 `profile/get/covers`）。 */
    suspend fun getCovers(
        uid: String,
        gsid: String,
        aid: String = "",
        clientFrom: String = ClientLogin.FROM,
    ): List<ProfileCoverItem> {
        return try {
            val root = get(
                path = "profile/get/covers",
                uid = uid,
                gsid = gsid,
                aid = aid,
                extra = mapOf("uid" to uid),
                clientFrom = clientFrom,
            )
            checkCoversResponse(root)
            val parsed = parseProfileCovers(root)
            val withPid = parsed.count { it.pid.isNotBlank() }
            logDebug(
                "CoboCovers",
                "getCovers ok count=${parsed.size} withPid=$withPid code=${root.optString("code")} msg=${root.optString("msg")} keys=${root.keys().asSequence().take(8).joinToString(",")}",
            )
            parsed
        } catch (t: Throwable) {
            logDebug("CoboCovers", "getCovers fail err=${compactThrowableSummary(t)}")
            throw t
        }
    }

    /** 提交完整有序的主页背景图 `pid` 列表（`;` 分隔，官方 `profile/set/pure/covers`），用于排序或删除单张封面。 */
    suspend fun setPureCovers(
        uid: String,
        gsid: String,
        aid: String = "",
        pids: List<String>,
        clientFrom: String = ClientLogin.FROM,
    ): List<ProfileCoverItem> {
        val cleaned = pids.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleaned.isEmpty()) throw ApiException("至少保留 1 张主页背景图")
        val joined = cleaned.joinToString(";")
        return try {
            val root = post(
                path = "profile/set/pure/covers",
                uid = uid,
                gsid = gsid,
                aid = aid,
                form = mapOf(
                    "uid" to uid,
                    "pids" to joined,
                ),
                clientFrom = clientFrom,
            )
            checkCoversResponse(root)
            val parsed = parseProfileCovers(root)
            logDebug(
                "CoboCovers",
                "setPureCovers ok reqCount=${cleaned.size} respCount=${parsed.size} code=${root.optString("code")} msg=${root.optString("msg")} keys=${root.keys().asSequence().take(8).joinToString(",")}",
            )
            parsed
        } catch (t: Throwable) {
            logDebug("CoboCovers", "setPureCovers fail reqCount=${cleaned.size} err=${compactThrowableSummary(t)}")
            throw t
        }
    }

    /** 上传并更换主页背景图：先上传图片拿到媒体 ID，再提交 `profile/set/pure/covers`。 */
    suspend fun updateCover(
        uid: String,
        gsid: String,
        aid: String = "",
        bytes: ByteArray,
        fileName: String = "cover.jpg",
        clientFrom: String = ClientLogin.FROM,
    ): JSONObject {
        val uploaded = uploadPic(
            uid = uid,
            gsid = gsid,
            aid = aid,
            bytes = bytes,
            fileName = fileName,
            md5Hex = md5Hex(bytes),
            clientFrom = clientFrom,
        )
        val existingPids = runCatching { getCovers(uid, gsid, aid, clientFrom = clientFrom).map { it.pid } }
            .getOrDefault(emptyList())
            .filter { it.isNotBlank() && it != uploaded.fid }
        val mergedPids = (listOf(uploaded.fid) + existingPids).joinToString(";")
        logDebug(
            "CoboCovers",
            "updateCover uploaded fidLen=${uploaded.fid.length} existingPids=${existingPids.size}",
        )
        return try {
            val root = post(
                path = "profile/set/pure/covers",
                uid = uid,
                gsid = gsid,
                aid = aid,
                form = mapOf(
                    "uid" to uid,
                    "pids" to mergedPids,
                    "covers" to uploaded.fid,
                    "pic_id" to uploaded.fid,
                ),
                clientFrom = clientFrom,
            )
            logDebug(
                "CoboCovers",
                "updateCover resp ok=${root.optString("ok")} errno=${root.optString("errno")} code=${root.optString("code")} msg=${root.optString("msg")} errmsg=${root.optString("errmsg")} keys=${root.keys().asSequence().take(10).joinToString(",")}",
            )
            checkCoversResponse(root)
        } catch (t: Throwable) {
            logDebug("CoboCovers", "updateCover fail err=${compactThrowableSummary(t)}")
            throw t
        }
    }

    internal fun buildPublishMediaJson(media: List<UploadedMedia>): String {
        val arr = JSONArray()
        for (item in media) {
            val obj = JSONObject()
                .put("createtype", "localfile")
                .put("fid", item.fid)
                .put("type", "pic")
                .put("pic_source", "0")
                .put("picStatus", "0")
            if (item.bypass.isNotBlank()) obj.put("bypass", item.bypass)
            if (item.md5.isNotBlank()) obj.put("pic_raw_md5", item.md5)
            if (item.isLivePhoto) {
                obj.put("subtype", item.subtype)
                obj.put("video", item.videoFid)
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    internal fun buildPublishParts(
        text: String,
        visible: Int = 0,
        media: List<UploadedMedia> = emptyList(),
        listId: String? = null,
        superTopicId: String? = null,
        syncMblog: Boolean = true,
    ): LinkedHashMap<String, String> {
        val parts = linkedMapOf<String, String>()
        val normalizedTopicId = normalizePublishSuperTopicId(superTopicId)
        parts["content"] = text
        if (normalizedTopicId != null) {
            // 超话微博必须公开可见，并携带 topic_id / sync_mblog 绑定到超话社区。
            parts["visible"] = "0"
            parts["topic_id"] = "1022:$normalizedTopicId"
            parts["sync_mblog"] = if (syncMblog) "1" else "0"
        } else {
            parts["visible"] = visible.toString()
            if (visible == 3 && !listId.isNullOrBlank()) {
                parts["list_id"] = listId
            }
        }
        if (media.isNotEmpty()) {
            parts["media"] = buildPublishMediaJson(media)
        }
        return parts
    }

    internal fun buildEditWeiboParts(
        mid: String,
        text: String,
        visible: Int = 0,
        media: List<UploadedMedia> = emptyList(),
        listId: String? = null,
    ): LinkedHashMap<String, String> {
        val parts = buildPublishParts(text, visible, media, listId)
        parts["mid"] = mid
        return parts
    }

    internal fun buildRepostParts(
        id: String,
        text: String,
        visible: Int = 0,
        media: List<UploadedMedia> = emptyList(),
        listId: String? = null,
        isComment: Boolean = false,
    ): LinkedHashMap<String, String> {
        val parts = linkedMapOf<String, String>()
        parts["id"] = id
        parts["status"] = text
        parts["visible"] = visible.toString()
        if (visible == 3 && !listId.isNullOrBlank()) {
            parts["list_id"] = listId
        }
        if (isComment) {
            parts["is_comment"] = "1"
        }
        if (media.isNotEmpty()) {
            parts["media"] = buildPublishMediaJson(media)
        }
        return parts
    }

    internal fun buildEditRepostParts(
        mid: String,
        originalId: String,
        text: String,
        visible: Int = 0,
        media: List<UploadedMedia> = emptyList(),
        listId: String? = null,
    ): LinkedHashMap<String, String> {
        val parts = buildRepostParts(originalId, text, visible, media, listId)
        parts["mid"] = mid
        return parts
    }

    internal fun buildCommentParts(
        id: String,
        text: String,
        media: List<UploadedMedia> = emptyList(),
        alsoRepost: Boolean = false,
    ): LinkedHashMap<String, String> {
        val parts = linkedMapOf<String, String>()
        parts["id"] = id
        parts["comment"] = if (media.isNotEmpty() && text.isBlank()) "图片评论" else text
        if (alsoRepost) {
            parts["is_repost"] = "1"
        }
        if (media.isNotEmpty()) {
            parts["media"] = buildPublishMediaJson(media)
        }
        return parts
    }

    internal fun buildReplyCommentParts(
        id: String,
        cid: String,
        text: String,
        media: List<UploadedMedia> = emptyList(),
    ): LinkedHashMap<String, String> {
        val parts = linkedMapOf<String, String>()
        parts["id"] = id
        parts["cid"] = cid
        parts["comment"] = if (media.isNotEmpty() && text.isBlank()) "图片评论" else text
        if (media.isNotEmpty()) {
            parts["media"] = buildPublishMediaJson(media)
        }
        return parts
    }

    internal fun parseMediaDiscovery(root: JSONObject): MediaDiscovery {
        val pic = root.optJSONObject("pic") ?: root.optJSONObject("image")
        val picInitUrl = pic?.str("init_url").orEmpty()
        val picUploadUrl = pic?.str("upload_url").orEmpty()
        val picBypass = pic?.str("bypass").orEmpty().ifBlank { "unistore.image" }
        if (picInitUrl.isBlank()) throw ApiException("获取图片上传配置失败")
        val live = root.optJSONObject("livephoto")
        val liveInitUrl = live?.str("init_url").orEmpty()
        val liveDiscovery = if (liveInitUrl.isNotBlank()) {
            PicDiscovery(
                initUrl = liveInitUrl,
                uploadUrl = live?.str("upload_url").orEmpty(),
                bypass = live?.str("bypass").orEmpty().ifBlank { "unistore.video" },
            )
        } else {
            null
        }
        return MediaDiscovery(
            pic = PicDiscovery(initUrl = picInitUrl, uploadUrl = picUploadUrl, bypass = picBypass),
            livePhoto = liveDiscovery,
        )
    }

    internal fun parsePicDiscovery(root: JSONObject): PicDiscovery =
        parseMediaDiscovery(root).pic

    internal fun parseUploadInit(root: JSONObject, fallbackUploadUrl: String): PicUploadInit {
        checkSuccess(root)
        val auth = root.str("auth")
        val uploadId = root.str("upload_id")
        if (uploadId.isNotBlank()) {
            val mediaId = root.str("media_id")
            val strategy = root.optJSONObject("strategy")
            val chunkKb = strategy?.int("chunk_size", 4096) ?: 4096
            val chunkBytes = if (chunkKb > 0) chunkKb * 1024 else DEFAULT_CHUNK_BYTES
            val uploadProtocol = strategy?.str("upload_protocol").orEmpty()
            if (mediaId.isBlank() || fallbackUploadUrl.isBlank()) {
                throw ApiException("图片上传初始化失败")
            }
            return PicUploadInit.Mss(
                uploadId = uploadId,
                mediaId = mediaId,
                uploadProtocol = uploadProtocol,
                uploadUrl = fallbackUploadUrl,
                chunkBytes = chunkBytes,
                auth = auth,
            )
        }
        val fileToken = root.str("fileToken")
        val urlTag = root.str("urlTag")
        val chunkKb = root.int("length", 4096)
        val chunkBytes = if (chunkKb > 0) chunkKb * 1024 else DEFAULT_CHUNK_BYTES
        val uploadUrl = root.str("upload_url").ifBlank { fallbackUploadUrl }
        if (fileToken.isBlank() || uploadUrl.isBlank()) {
            throw ApiException("图片上传初始化失败")
        }
        return PicUploadInit.Legacy(
            fileToken = fileToken,
            urlTag = urlTag,
            uploadUrl = uploadUrl,
            chunkBytes = chunkBytes,
            auth = auth,
        )
    }

    private suspend fun discoverUploadEndpoints(
        uid: String,
        gsid: String,
        aid: String,
        clientFrom: String = ClientLogin.FROM,
    ): MediaDiscovery {
        val now = currentTimeMillis()
        val cached = mediaDiscoveryCache
        if (cached != null && cached.uid == uid && now - cached.fetchedAtMs < PIC_DISCOVERY_TTL_MS) {
            return cached.info
        }
        val root = get(
            path = "multimedia/multidiscovery",
            uid = uid,
            gsid = gsid,
            aid = aid,
            extra = mapOf(
                "source" to SHARE_SOURCE,
                "moduleID" to "700",
                "version" to "3",
                "auth_accept" to "video",
            ),
            clientFrom = clientFrom,
        )
        val info = parseMediaDiscovery(root)
        mediaDiscoveryCache = MediaDiscoveryCache(uid = uid, fetchedAtMs = now, info = info)
        return info
    }

    private fun uploadNetworkStatus(): String = when (Api.networkType()) {
        "wifi" -> "wifi"
        "4g" -> "4g"
        else -> "N/A"
    }

    internal fun md5Hex(bytes: ByteArray): String =
        com.cobo.app.platform.md5Hex(bytes)

    private fun buildUploadQueryBase(
        uid: String,
        gsid: String,
        aid: String,
        includeGsid: Boolean,
        includeSource: Boolean,
        protocol: WeiboClientProtocol = WeiboClientProtocol.V16,
    ): LinkedHashMap<String, String?> {
        val query = linkedMapOf<String, String?>()
        ClientLogin.putCommonParams(query, protocol)
        query["s"] = ClientLogin.signInfo(uid, protocol.from)
        if (includeGsid) query["gsid"] = gsid
        if (includeSource) {
            query["source"] = SHARE_SOURCE
            query["moduleID"] = "700"
        }
        val iVal = ClientLogin.iValue()
        if (iVal.isNotBlank()) query["i"] = iVal
        query["status"] = uploadNetworkStatus()
        if (aid.isNotBlank()) query["aid"] = aid
        return query
    }

    private suspend fun uploadFile(
        uid: String,
        gsid: String,
        aid: String,
        endpoint: PicDiscovery,
        uploadType: String,
        bytes: ByteArray,
        fileName: String,
        md5Hex: String,
        ori: String = "0",
        clientFrom: String = ClientLogin.FROM,
    ): String {
        val protocol = WeiboClientProtocol.forFrom(clientFrom)
        val ua = Api.clientHeaderUa(protocol)
        val initProps = JSONObject().put("ori", ori).toString()
        val initQuery = buildUploadQueryBase(
            uid = uid,
            gsid = gsid,
            aid = aid,
            includeGsid = true,
            includeSource = false,
            protocol = protocol,
        ).apply {
            put("type", uploadType)
            put("check", md5Hex)
            put("name", fileName)
            put("length", bytes.size.toString())
            put("mediaprops", initProps)
        }
        val initResp = Api.containerUrlGetShare(endpoint.initUrl, initQuery, ClientLogin.validatorHeaders(uid), ua = ua)
        ClientLogin.recordValidator(initResp.xValidator)
        val plan = parseUploadInit(initResp.json, endpoint.uploadUrl)

        val oriInt = ori.toIntOrNull() ?: 0
        val totalChunks = (bytes.size + plan.chunkBytes - 1) / plan.chunkBytes
        var legacyFid = ""
        for (index in 0 until totalChunks) {
            val start = index * plan.chunkBytes
            val end = minOf(bytes.size, start + plan.chunkBytes)
            val chunk = if (start == 0 && end == bytes.size) bytes else bytes.copyOfRange(start, end)
            val chunkMd5 = if (totalChunks == 1) md5Hex else md5Hex(chunk)
            val headers = ClientLogin.validatorHeaders(uid).apply {
                if (plan.auth.isNotBlank()) put("X-Up-Auth", plan.auth)
            }
            val uploadQuery = buildUploadQueryBase(
                uid = uid,
                gsid = gsid,
                aid = aid,
                includeGsid = plan.auth.isBlank(),
                includeSource = true,
                protocol = protocol,
            )
            val targetUrl = when (plan) {
                is PicUploadInit.Mss -> {
                    uploadQuery["uid"] = uid
                    uploadQuery["count"] = totalChunks.toString()
                    uploadQuery["index"] = index.toString()
                    uploadQuery["size"] = chunk.size.toString()
                    uploadQuery["check"] = chunkMd5
                    uploadQuery["startloc"] = start.toString()
                    uploadQuery["upload_id"] = plan.uploadId
                    uploadQuery["media_id"] = plan.mediaId
                    uploadQuery["upload_protocol"] = plan.uploadProtocol
                    plan.uploadUrl
                }
                is PicUploadInit.Legacy -> {
                    val sendProps = JSONObject()
                        .put("ori", oriInt)
                        .put("pri", 0)
                        .put("print_mark", 0)
                        .toString()
                    uploadQuery["act"] = "send"
                    uploadQuery["chunkcount"] = totalChunks.toString()
                    uploadQuery["chunkindex"] = index.toString()
                    uploadQuery["chunksize"] = chunk.size.toString()
                    uploadQuery["urltag"] = plan.urlTag
                    uploadQuery["sectioncheck"] = chunkMd5
                    uploadQuery["startloc"] = start.toString()
                    uploadQuery["filecheck"] = md5Hex
                    uploadQuery["filetoken"] = plan.fileToken
                    uploadQuery["filelength"] = bytes.size.toString()
                    uploadQuery["type"] = uploadType
                    uploadQuery["file_source"] = "9"
                    uploadQuery["mediaprops"] = sendProps
                    plan.uploadUrl
                }
            }
            val resp = Api.containerUrlPostBytesShare(
                fullUrl = targetUrl,
                query = uploadQuery,
                bytes = chunk,
                headers = headers,
                ua = ua,
            )
            ClientLogin.recordValidator(resp.xValidator)
            checkSuccess(resp.json)
            when (plan) {
                is PicUploadInit.Mss -> {
                    if (!resp.json.optBoolean("result", false)) {
                        throw ApiException(ClientLogin.errorMessage(resp.json))
                    }
                }
                is PicUploadInit.Legacy -> {
                    val id = if (uploadType == "livephoto") {
                        resp.json.str("usid")
                            .ifBlank { resp.json.str("fid") }
                            .ifBlank { resp.json.str("pic_id") }
                    } else {
                        resp.json.str("pic_id")
                            .ifBlank { resp.json.str("fid") }
                            .ifBlank { resp.json.str("usid") }
                    }
                    if (id.isNotBlank()) legacyFid = id
                }
            }
        }
        return when (plan) {
            is PicUploadInit.Mss -> plan.mediaId
            is PicUploadInit.Legacy -> legacyFid.ifBlank {
                throw ApiException(if (uploadType == "livephoto") "实况视频上传失败" else "图片上传失败")
            }
        }
    }

    suspend fun uploadPic(
        uid: String,
        gsid: String,
        aid: String = "",
        bytes: ByteArray,
        fileName: String,
        md5Hex: String,
        clientFrom: String = ClientLogin.FROM,
    ): UploadedMedia {
        if (bytes.isEmpty()) throw ApiException("图片内容为空")
        val protocol = WeiboClientProtocol.forFrom(clientFrom)
        val resolvedAid = aid.ifBlank { ClientLogin.ensureAid(protocol) }
        val discovery = discoverUploadEndpoints(uid, gsid, resolvedAid, clientFrom = protocol.from)
        val fid = uploadFile(
            uid = uid,
            gsid = gsid,
            aid = resolvedAid,
            endpoint = discovery.pic,
            uploadType = "pic",
            bytes = bytes,
            fileName = fileName,
            md5Hex = md5Hex,
            ori = "0",
            clientFrom = protocol.from,
        )
        return UploadedMedia(fid = fid, md5 = md5Hex, bypass = discovery.pic.bypass)
    }

    suspend fun uploadLivePhoto(
        uid: String,
        gsid: String,
        aid: String = "",
        stillBytes: ByteArray,
        videoBytes: ByteArray,
        stillFileName: String = "pic.jpg",
        videoFileName: String = "live.mov",
        subtype: String = "livephoto",
        clientFrom: String = ClientLogin.FROM,
    ): UploadedMedia {
        if (stillBytes.isEmpty()) throw ApiException("图片内容为空")
        if (videoBytes.isEmpty()) throw ApiException("实况视频内容为空")
        val protocol = WeiboClientProtocol.forFrom(clientFrom)
        val resolvedAid = aid.ifBlank { ClientLogin.ensureAid(protocol) }
        val discovery = discoverUploadEndpoints(uid, gsid, resolvedAid, clientFrom = protocol.from)
        val liveEndpoint = discovery.livePhoto ?: throw ApiException("获取实况图上传配置失败")
        val stillMd5 = md5Hex(stillBytes)
        val videoMd5 = md5Hex(videoBytes)
        val picFid = uploadFile(
            uid = uid,
            gsid = gsid,
            aid = resolvedAid,
            endpoint = discovery.pic,
            uploadType = "pic",
            bytes = stillBytes,
            fileName = stillFileName,
            md5Hex = stillMd5,
            ori = "1",
            clientFrom = protocol.from,
        )
        val videoUsid = uploadFile(
            uid = uid,
            gsid = gsid,
            aid = resolvedAid,
            endpoint = liveEndpoint,
            uploadType = "livephoto",
            bytes = videoBytes,
            fileName = videoFileName,
            md5Hex = videoMd5,
            ori = "1",
            clientFrom = protocol.from,
        )
        return UploadedMedia(
            fid = picFid,
            md5 = stillMd5,
            bypass = discovery.pic.bypass,
            subtype = subtype,
            videoFid = videoUsid,
        )
    }

    /**
     * `page/get_search_suggest` 返回顶层数组：`["关键词", [{"card": {...}}, ...]]`。
     * 兼容普通词条（`desc_dark` / `desc`）以及内嵌大V卡片（`card.user` / `card.users`）。
     */
    internal fun parseSearchSuggestResult(rawText: String): SearchSuggestResult {
        val root = runCatching { JSONArray(rawText) }.getOrNull() ?: return SearchSuggestResult(emptyList())
        val arr = root.optJSONArray(1) ?: return SearchSuggestResult(emptyList())
        val keywords = ArrayList<String>(arr.length())
        val directUsers = LinkedHashMap<String, User>()
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val card = item.optJSONObject("card") ?: item
            val embeddedUser = User.from(card.optJSONObject("user") ?: item.optJSONObject("user"))
            if (embeddedUser != null) {
                directUsers.putIfAbsent(embeddedUser.id, embeddedUser)
            }
            card.optJSONArray("users")?.let { arrUsers ->
                for (j in 0 until arrUsers.length()) {
                    User.from(arrUsers.optJSONObject(j))?.let { directUsers.putIfAbsent(it.id, it) }
                }
            }
            if (embeddedUser == null) {
                val word = normalizeSearchSuggestKeyword(card.str("desc_dark"))
                    .ifBlank { normalizeSearchSuggestKeyword(card.str("desc")) }
                if (word.isNotBlank() && word !in keywords) keywords.add(word)
            }
        }
        return SearchSuggestResult(keywords = keywords, users = directUsers.values.toList())
    }

    /** `page/get_search_suggest` 词条快捷解析（保留供现有调用/测试复用）。 */
    fun parseSearchSuggest(rawText: String): List<String> =
        parseSearchSuggestResult(rawText).keywords
}
