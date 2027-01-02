package com.cobo.app.mcp

import com.cobo.app.App
import com.cobo.app.FeedTopAction
import com.cobo.app.data.Comment
import com.cobo.app.data.CommentSort
import com.cobo.app.data.FeedPage
import com.cobo.app.data.HotBoard
import com.cobo.app.data.HotItem
import com.cobo.app.data.MessageItem
import com.cobo.app.data.NotificationItem
import com.cobo.app.data.NotificationTab
import com.cobo.app.data.RelationKind
import com.cobo.app.data.Repo
import com.cobo.app.data.SearchSort
import com.cobo.app.data.Status
import com.cobo.app.data.TopicChannel
import com.cobo.app.data.TopicItem
import com.cobo.app.data.User
import com.cobo.app.platform.stripHtmlToPlainText
import com.cobo.app.ui.Route
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

private const val MAX_OUTPUT_CHARS = 48_000
private const val MAX_BODY_CHARS = 2_000

internal data class LikeDiagnosticsSnapshot(
    val uid: String,
    val loginMode: String,
    val hasDesktopCookie: Boolean,
    val hasMobileCookie: Boolean,
    val remainingCooldownSec: Int,
    val activeErrno: String?,
    val clientBypassRemainingSec: Int,
    val inFlightStatuses: List<String>,
    val inFlightComments: List<String>,
)

/**
 * 完整的微博 MCP 工具执行器：对接 [App.repo]、[App.store]、[App.unread] 与 [McpAppBridge]，
 * 让 AI 客户端能读取、互动、发私信、切号、查诊断并操控实时 UI。所有输出均脱敏，绝不暴露 Cookie/Token/gsid。
 */
class WeiboMcpExecutor(
    private val repoProvider: () -> Repo = { App.repo },
) : McpToolHandler {

    override suspend fun execute(name: String, args: JsonObject): McpToolResult {
        if (!App.isRepoReady()) {
            return McpToolResult("Cobo 尚未初始化完成，请稍后重试", failed = true)
        }
        val repo = repoProvider()
        return try {
            when (name) {
                "get_session_status" -> handleSessionStatus(repo)
                "get_like_diagnostics" -> handleLikeDiagnostics(repo)
                "get_feed" -> handleFeed(repo, args)
                "get_follow_groups" -> handleFollowGroups(repo)
                "get_hot_search" -> handleHotSearch(repo, args)
                "search" -> handleSearch(repo, args)
                "get_topic" -> handleTopic(repo, args)
                "get_status" -> handleStatus(repo, args)
                "get_comments" -> handleComments(repo, args)
                "get_comment_replies" -> handleCommentReplies(repo, args)
                "get_reposts" -> handleReposts(repo, args)
                "get_user" -> handleUser(repo, args)
                "get_user_statuses" -> handleUserStatuses(repo, args)
                "get_relations" -> handleRelations(repo, args)
                "get_favorites" -> handleFavorites(repo, args)
                "get_notifications" -> handleNotifications(repo, args)
                "get_conversations" -> handleConversations(repo, args)
                "get_chat_messages" -> handleChatMessages(repo, args)
                "send_chat_message" -> handleSendChatMessage(repo, args)
                "delete_chat_message" -> handleDeleteChatMessage(repo, args)
                "like_status" -> handleLikeStatus(repo, args)
                "like_comment" -> handleLikeComment(repo, args)
                "favorite_status" -> handleFavoriteStatus(repo, args)
                "follow_user" -> handleFollowUser(repo, args)
                "comment_status" -> handleCommentStatus(repo, args)
                "reply_comment" -> handleReplyComment(repo, args)
                "repost_status" -> handleRepostStatus(repo, args)
                "publish_status" -> handlePublishStatus(repo, args)
                "delete_status" -> handleDeleteStatus(repo, args)
                "delete_comment" -> handleDeleteComment(repo, args)
                "switch_account" -> handleSwitchAccount(repo, args)
                "navigate_app" -> handleNavigateApp(args)
                "app_action" -> handleAppAction(args)
                else -> McpToolResult("不支持的工具：$name", failed = true)
            }
        } catch (c: CancellationException) {
            throw c
        } catch (t: Throwable) {
            McpToolResult(t.message?.takeIf { it.isNotBlank() } ?: "执行失败", failed = true)
        }
    }

    private suspend fun handleSessionStatus(repo: Repo): McpToolResult {
        val diag = repo.likeDiagnostics()
        val accounts = App.store.accounts()
        val unread = if (App.isUnreadReady()) App.unread.state else null
        val navDesc = McpAppBridge.currentNavSummary()
        val text = buildString {
            appendLine("## Cobo 会话与运行状态")
            appendLine("- 当前登录：${if (repo.guest) "未登录 / 纯本地访客" else "UID ${diag.uid.ifBlank { "未知" }} (${diag.loginMode})"}")
            appendLine("- 通道能力：客户端=${repo.isClientChannel()} · 桌面端Cookie=${diag.hasDesktopCookie} · 移动端Cookie=${diag.hasMobileCookie}")
            appendLine("- 点赞冷却：剩余 ${diag.remainingCooldownSec}s${diag.activeErrno?.let { " (errno=$it)" }.orEmpty()} · 客户端绕过剩余 ${diag.clientBypassRemainingSec}s")
            appendLine("- 实时界面：$navDesc")
            if (unread != null) {
                appendLine("- 未读数：评论=${unread.comment} · @微博=${unread.mentionStatus} · @评论=${unread.mentionComment} · 赞=${unread.attitude} · 私信=${unread.dmSingle} · 首页新博=${unread.statusHome}")
            }
            if (accounts.isNotEmpty()) {
                appendLine("\n### 已保存账号（${accounts.size}）")
                accounts.forEach { acc ->
                    val currentTag = if (acc.uid == diag.uid && !repo.guest) " [当前]" else ""
                    val typeTag = if (acc.gsid.isNotBlank()) "客户端登录" else "网页登录"
                    appendLine("- ${acc.name.ifBlank { "未命名" }} (UID ${acc.uid}) · $typeTag$currentTag")
                }
            }
        }.trim()
        return ok(text)
    }

    private fun handleLikeDiagnostics(repo: Repo): McpToolResult {
        val diag = repo.likeDiagnostics()
        val events = McpAppBridge.recentLikeEvents()
        val text = buildString {
            appendLine("## 点赞链路诊断（脱敏）")
            appendLine("- 当前账号：${diag.uid.ifBlank { "未登录" }} (${diag.loginMode})")
            appendLine("- 通道就绪：客户端=${repo.isClientChannel()} · 桌面端=${diag.hasDesktopCookie} · 移动端=${diag.hasMobileCookie}")
            appendLine("- 本地冷却：剩余 ${diag.remainingCooldownSec}s · 最近频控码=${diag.activeErrno ?: "无"}")
            appendLine("- 客户端绕过：${if (diag.clientBypassRemainingSec > 0) "生效中（剩余 ${diag.clientBypassRemainingSec}s）" else "未绕过"}")
            appendLine("- 在途点赞：微博=${diag.inFlightStatuses.size} 条 · 评论=${diag.inFlightComments.size} 条")
            appendLine("\n### 最近 CoboLike 记录（最新在前，共 ${events.size} 条）")
            if (events.isEmpty()) {
                appendLine("暂无点赞请求记录")
            } else {
                events.forEach { appendLine("- $it") }
            }
        }.trim()
        return ok(text)
    }

    private suspend fun handleFeed(repo: Repo, args: JsonObject): McpToolResult {
        val type = args.str("type") ?: "friends"
        val cursor = args.str("cursor")
        val limit = (args.int("limit") ?: 20).coerceIn(1, 50)
        val page: FeedPage = when (type) {
            "friends" -> repo.friends(maxId = cursor, force = cursor == null)
            "recommend" -> repo.container(cid = "102803", sinceId = cursor, force = cursor == null)
            "hot" -> repo.discoverHot(cursor = cursor, force = cursor == null)
            "circle" -> repo.circle(maxId = cursor, force = cursor == null)
            "special" -> repo.special(maxId = cursor, force = cursor == null)
            "group" -> {
                val gid = args.str("gid").orEmpty()
                if (gid.isBlank()) return McpToolResult("type=group 时必须提供 gid（可先调用 get_follow_groups 获取）", failed = true)
                repo.groupFeed(gid = gid, maxId = cursor)
            }
            else -> return McpToolResult("不支持的信息流类型：$type", failed = true)
        }
        return ok(formatFeedPage("信息流 ($type)", page, limit))
    }

    private suspend fun handleFollowGroups(repo: Repo): McpToolResult {
        val groups = repo.followGroups(force = true)
        if (groups.isEmpty()) return ok("暂无关注分组（或未登录）")
        val text = buildString {
            appendLine("## 关注分组（${groups.size}）")
            groups.forEach { g -> appendLine("- ${g.title} · gid=${g.gid}") }
        }.trim()
        return ok(text)
    }

    private suspend fun handleHotSearch(repo: Repo, args: JsonObject): McpToolResult {
        val board = when (args.str("board")) {
            "fun" -> HotBoard.Fun
            "social" -> HotBoard.Social
            "life" -> HotBoard.Life
            "mine" -> HotBoard.Mine
            "tech" -> HotBoard.Tech
            "sports" -> HotBoard.Sports
            "acg" -> HotBoard.Acg
            else -> HotBoard.Realtime
        }
        val items = repo.hot(board = board, force = true)
        if (items.isEmpty()) return ok("暂无热搜数据")
        val text = buildString {
            appendLine("## 微博热搜 · ${board.label}（${items.size} 条）")
            items.take(50).forEachIndexed { idx, item ->
                appendLine(formatHotItem(idx + 1, item))
            }
        }.trim()
        return ok(text)
    }

    private suspend fun handleSearch(repo: Repo, args: JsonObject): McpToolResult {
        val query = args.str("query").orEmpty().trim()
        val type = args.str("type") ?: "status"
        val page = args.int("page") ?: 1
        return when (type) {
            "user" -> {
                val users = repo.searchUsers(query, page = page, force = true)
                if (users.isEmpty()) ok("未搜索到匹配用户") else ok(formatUsers("用户搜索「$query」(第 $page 页)", users))
            }
            "topic" -> {
                val topics = repo.searchTopics(query, page = page, force = true)
                if (topics.isEmpty()) ok("未搜索到匹配话题") else ok(formatTopics("话题搜索「$query」(第 $page 页)", topics))
            }
            "picture" -> ok(formatFeedPage("图片搜索「$query」(第 $page 页)", repo.searchPictures(query, page = page, force = true), 20))
            "video" -> ok(formatFeedPage("视频搜索「$query」(第 $page 页)", repo.searchVideos(query, page = page, force = true), 20))
            "following" -> ok(formatFeedPage("关注人搜索「$query」(第 $page 页)", repo.searchFollowing(query, page = page, force = true), 20))
            else -> {
                val sort = when (args.str("sort")) {
                    "latest" -> SearchSort.Latest
                    "hot" -> SearchSort.Hot
                    else -> SearchSort.Comprehensive
                }
                val res = repo.search(query = query, page = page, force = true, sort = sort)
                ok(formatFeedPage("微博搜索「$query」(${sort.label} · 第 $page 页)", res, 20))
            }
        }
    }

    private suspend fun handleTopic(repo: Repo, args: JsonObject): McpToolResult {
        val tag = args.str("tag").orEmpty().trim().trim('#')
        val page = args.int("page") ?: 1
        val channel = when (args.str("channel")) {
            "latest" -> TopicChannel.Latest
            "hot" -> TopicChannel.Hot
            "pictures" -> TopicChannel.Pictures
            "videos" -> TopicChannel.Videos
            "following" -> TopicChannel.Following
            else -> TopicChannel.Comprehensive
        }
        val feed = repo.topicChannelFeed(query = tag, channel = channel, cursor = page.toString(), force = true)
        return ok(formatFeedPage("话题 #$tag# (${channel.label} · 第 $page 页)", feed, 20))
    }

    private suspend fun handleStatus(repo: Repo, args: JsonObject): McpToolResult {
        val id = args.str("id").orEmpty()
        val force = args.bool("force") ?: false
        val raw = repo.detail(id = id, force = force)
            ?: return McpToolResult("未找到微博 $id（可能已删除或无权查看）", failed = true)
        val status = runCatching { repo.expandStatusLongText(raw, force = force) }.getOrDefault(raw)
        return ok(formatStatusDetail(status))
    }

    private suspend fun handleComments(repo: Repo, args: JsonObject): McpToolResult {
        val id = args.str("id").orEmpty()
        val mid = args.str("mid").orEmpty().ifBlank { id }
        val sort = if (args.str("sort") == "time") CommentSort.Time else CommentSort.Hot
        val cursor = args.str("cursor")
        val page = args.int("page") ?: 1
        val result = repo.comments(id = id, mid = mid, sort = sort, maxId = cursor, page = page, force = true)
        val text = buildString {
            appendLine("## 评论列表 · 微博 $id (${if (sort == CommentSort.Hot) "按热度" else "按时间"} · ${result.items.size} 条)")
            if (result.items.isEmpty()) {
                appendLine("暂无评论")
            } else {
                result.items.take(30).forEach { c ->
                    appendLine(formatComment(c))
                    appendLine()
                }
            }
            if (result.maxId.isNotBlank() && result.maxId != "0") {
                appendLine("next_cursor: ${result.maxId}")
            }
            if (result.nextPage > 0) {
                appendLine("next_page: ${result.nextPage}")
            }
        }.trim()
        return ok(text)
    }

    private suspend fun handleCommentReplies(repo: Repo, args: JsonObject): McpToolResult {
        val cid = args.str("cid").orEmpty()
        val cursor = args.str("cursor")
        val result = repo.commentReplies(cid = cid, maxId = cursor, force = true)
        val text = buildString {
            appendLine("## 楼中楼回复 · 评论 $cid（${result.items.size} 条）")
            if (result.items.isEmpty()) {
                appendLine("暂无更多回复")
            } else {
                result.items.take(30).forEach { c ->
                    appendLine(formatComment(c))
                    appendLine()
                }
            }
            if (result.maxId.isNotBlank() && result.maxId != "0") {
                appendLine("next_cursor: ${result.maxId}")
            }
        }.trim()
        return ok(text)
    }

    private suspend fun handleReposts(repo: Repo, args: JsonObject): McpToolResult {
        val id = args.str("id").orEmpty()
        val mid = args.str("mid").orEmpty().ifBlank { id }
        val page = args.int("page") ?: 1
        val result = repo.reposts(id = id, mid = mid, page = page, force = true)
        val text = buildString {
            appendLine("## 转发列表 · 微博 $id (第 $page 页 · ${result.items.size} 条)")
            if (result.items.isEmpty()) {
                appendLine("暂无转发")
            } else {
                result.items.take(30).forEach { s ->
                    appendLine(formatStatusSummary(s))
                    appendLine()
                }
            }
            if (result.nextPage > 0) {
                appendLine("next_page: ${result.nextPage}")
            }
        }.trim()
        return ok(text)
    }

    private suspend fun handleUser(repo: Repo, args: JsonObject): McpToolResult {
        val rawUid = args.str("uid").orEmpty().trim()
        val rawName = args.str("name").orEmpty().trim()
        val uid = when {
            rawUid.isNotBlank() -> rawUid
            rawName.isNotBlank() -> repo.uidForName(rawName)
                ?: return McpToolResult("未找到昵称为「$rawName」的用户", failed = true)
            else -> repo.currentUidOrNull()
                ?: return McpToolResult("请提供 uid 或 name，或先登录账号", failed = true)
        }
        val user = repo.profile(uid = uid, force = true)
            ?: return McpToolResult("无法读取用户 $uid 的资料", failed = true)
        val text = buildString {
            appendLine("## ${user.name} (UID ${user.id})")
            if (user.verified && user.verifiedReason.isNotBlank()) {
                appendLine("- 认证：${user.verifiedReason}")
            }
            if (user.description.isNotBlank()) {
                appendLine("- 简介：${cleanText(user.description)}")
            }
            appendLine("- 关注 ${user.friends} · 粉丝 ${user.followers} · 微博 ${user.statuses}")
            appendLine("- 关系：${if (user.following) "已关注" else "未关注"}${if (user.specialFollow) " · 特别关注" else ""}")
        }.trim()
        return ok(text)
    }

    private suspend fun handleUserStatuses(repo: Repo, args: JsonObject): McpToolResult {
        val uid = args.str("uid").orEmpty()
        val cursor = args.str("cursor")
        val feature = args.int("feature")
        val page = repo.userStatuses(uid = uid, sinceId = cursor, force = cursor == null, feature = feature)
        return ok(formatFeedPage("用户 $uid 的微博", page, 20))
    }

    private suspend fun handleRelations(repo: Repo, args: JsonObject): McpToolResult {
        val uid = args.str("uid").orEmpty()
        val kind = if (args.str("kind") == "followers") RelationKind.Followers else RelationKind.Following
        val page = args.int("page") ?: 1
        val users = repo.relations(uid = uid, kind = kind, page = page, force = true)
        val title = if (kind == RelationKind.Followers) "粉丝列表" else "关注列表"
        if (users.isEmpty()) return ok("$title 为空（第 $page 页）")
        return ok(formatUsers("用户 $uid 的$title (第 $page 页)", users))
    }

    private suspend fun handleFavorites(repo: Repo, args: JsonObject): McpToolResult {
        val cursor = args.str("cursor")
        val page = runCatching { repo.cloudFavorites(cursor = cursor, force = true) }
            .getOrElse { repo.favorites(cursor = cursor, force = true) }
        return ok(formatFeedPage("我的收藏", page, 20))
    }

    private suspend fun handleNotifications(repo: Repo, args: JsonObject): McpToolResult {
        val tab = when (args.str("tab")) {
            "at_weibo" -> NotificationTab.AtWeibo
            "at_comment" -> NotificationTab.AtComment
            "sent_comment" -> NotificationTab.SentComment
            "like" -> NotificationTab.Like
            else -> NotificationTab.Comment
        }
        val cursor = args.str("cursor")
        val page = repo.notifications(tab = tab, maxId = cursor)
        val text = buildString {
            appendLine("## 通知 · ${tab.label}")
            if (page.statuses.isNotEmpty()) {
                page.statuses.take(20).forEach { s ->
                    appendLine(formatStatusSummary(s))
                    appendLine()
                }
            }
            if (page.notifications.isNotEmpty()) {
                page.notifications.take(25).forEach { item ->
                    appendLine(formatNotificationItem(item))
                    appendLine()
                }
            }
            if (page.statuses.isEmpty() && page.notifications.isEmpty()) {
                appendLine("暂无通知")
            }
            if (!page.nextCursor.isNullOrBlank()) {
                appendLine("next_cursor: ${page.nextCursor}")
            }
        }.trim()
        return ok(text)
    }

    private suspend fun handleConversations(repo: Repo, args: JsonObject): McpToolResult {
        val page = args.int("page") ?: 1
        val list = repo.messages(page = page, force = true)
        if (list.isEmpty()) return ok("暂无私信或群聊会话（第 $page 页）")
        val text = buildString {
            appendLine("## 会话列表（第 $page 页 · ${list.size} 条）")
            list.take(30).forEach { item -> appendLine(formatConversation(item)) }
        }.trim()
        return ok(text)
    }

    private suspend fun handleChatMessages(repo: Repo, args: JsonObject): McpToolResult {
        val uid = args.str("uid").orEmpty()
        val gid = args.str("gid").orEmpty()
        if (uid.isBlank() && gid.isBlank()) {
            return McpToolResult("请提供 uid（一对一私信）或 gid（群聊）", failed = true)
        }
        val maxId = args.str("max_id")
        val count = (args.int("count") ?: 20).coerceIn(1, 50)
        val page = repo.chat(uid = uid, gid = gid, maxId = maxId, count = count, force = true)
        val text = buildString {
            appendLine("## 聊天记录 · ${page.title.ifBlank { if (gid.isNotBlank()) "群 $gid" else "UID $uid" }}（共 ${page.messages.size} 条）")
            if (page.messages.isEmpty()) {
                appendLine("暂无聊天记录")
            } else {
                page.messages.forEach { msg ->
                    val sender = page.users[msg.senderId]?.name?.ifBlank { msg.senderId } ?: msg.senderId
                    val quote = if (msg.quoteText.isNotBlank()) " [引用 ${msg.quoteSender}: ${cleanText(msg.quoteText, 80)}]" else ""
                    val media = when {
                        msg.isImage -> " [图片]"
                        msg.isVideo -> " [视频]"
                        msg.isRecalled -> " [已撤回]"
                        else -> ""
                    }
                    appendLine("- [${msg.id}] ${msg.createdAt} · $sender (UID ${msg.senderId}): ${cleanText(msg.text, 500)}$quote$media")
                }
            }
            if (page.hasMore && page.messages.isNotEmpty()) {
                appendLine("next_max_id: ${page.messages.last().id}")
            }
        }.trim()
        return ok(text)
    }

    private suspend fun handleSendChatMessage(repo: Repo, args: JsonObject): McpToolResult {
        val uid = args.str("uid").orEmpty()
        val gid = args.str("gid").orEmpty()
        val text = args.str("text").orEmpty().trim()
        val replyTo = args.str("reply_to")
        if (uid.isBlank() && gid.isBlank()) {
            return McpToolResult("请提供 uid（私信对方）或 gid（群聊 ID）", failed = true)
        }
        val sent = repo.sendChat(uid = uid, text = text, gid = gid, replyTo = replyTo)
        App.notifyMessagesChanged()
        val target = if (gid.isNotBlank()) "群聊 $gid" else "用户 $uid"
        return ok("已发送消息给 $target${sent?.id?.takeIf { it.isNotBlank() }?.let { " (msg_id=$it)" }.orEmpty()}")
    }

    private suspend fun handleDeleteChatMessage(repo: Repo, args: JsonObject): McpToolResult {
        val messageId = args.str("message_id").orEmpty()
        val uid = args.str("uid").orEmpty()
        val gid = args.str("gid").orEmpty()
        repo.deleteChatMessage(messageId = messageId, uid = uid, gid = gid)
        App.notifyMessagesChanged()
        return ok("已删除聊天消息 $messageId")
    }

    private suspend fun handleLikeStatus(repo: Repo, args: JsonObject): McpToolResult {
        val id = args.str("id").orEmpty()
        val targetLiked = args.bool("liked") ?: true
        // Repo.like 的第二个参数是「当前是否已赞」，内部会取反执行（liked=false -> 点赞，liked=true -> 取消点赞）。
        repo.like(id = id, liked = !targetLiked)
        val diag = repo.likeDiagnostics()
        val lastEvent = McpAppBridge.recentLikeEvents().firstOrNull().orEmpty()
        val actionText = if (targetLiked) "点赞" else "取消点赞"
        return ok("${actionText}微博 $id 成功 · 通道记录：${lastEvent.ifBlank { "无" }} · 当前冷却=${diag.remainingCooldownSec}s · 客户端绕过剩余=${diag.clientBypassRemainingSec}s")
    }

    private suspend fun handleLikeComment(repo: Repo, args: JsonObject): McpToolResult {
        val id = args.str("id").orEmpty()
        val targetLiked = args.bool("liked") ?: true
        repo.likeComment(id = id, liked = !targetLiked)
        val diag = repo.likeDiagnostics()
        val lastEvent = McpAppBridge.recentLikeEvents().firstOrNull().orEmpty()
        val actionText = if (targetLiked) "点赞" else "取消点赞"
        return ok("${actionText}评论 $id 成功 · 通道记录：${lastEvent.ifBlank { "无" }} · 当前冷却=${diag.remainingCooldownSec}s · 客户端绕过剩余=${diag.clientBypassRemainingSec}s")
    }

    private suspend fun handleFavoriteStatus(repo: Repo, args: JsonObject): McpToolResult {
        val id = args.str("id").orEmpty()
        val targetFav = args.bool("favorited") ?: true
        repo.favorite(id = id, favorited = !targetFav)
        return ok("${if (targetFav) "收藏" else "取消收藏"}微博 $id 成功")
    }

    private suspend fun handleFollowUser(repo: Repo, args: JsonObject): McpToolResult {
        val uid = args.str("uid").orEmpty()
        val follow = args.bool("follow") ?: true
        val okFlag = repo.follow(uid = uid, follow = follow)
        if (okFlag) App.notifyFollowChanged()
        return ok("${if (follow) "关注" else "取消关注"}用户 $uid ${if (okFlag) "成功" else "已在处理中"}")
    }

    private suspend fun handleCommentStatus(repo: Repo, args: JsonObject): McpToolResult {
        val id = args.str("id").orEmpty()
        val mid = args.str("mid").orEmpty().ifBlank { id }
        val text = args.str("text").orEmpty().trim()
        val okFlag = repo.comment(id = id, mid = mid, text = text)
        return if (okFlag) {
            App.requestDetailRefresh(id)
            ok("已评论微博 $id")
        } else {
            McpToolResult("评论微博 $id 失败", failed = true)
        }
    }

    private suspend fun handleReplyComment(repo: Repo, args: JsonObject): McpToolResult {
        val id = args.str("id").orEmpty()
        val mid = args.str("mid").orEmpty().ifBlank { id }
        val cid = args.str("cid").orEmpty()
        val text = args.str("text").orEmpty().trim()
        val created = repo.replyComment(id = id, mid = mid, cid = cid, text = text)
        App.requestDetailRefresh(id)
        return ok("已回复评论 $cid（新回复 ID=${created.id}）")
    }

    private suspend fun handleRepostStatus(repo: Repo, args: JsonObject): McpToolResult {
        val id = args.str("id").orEmpty()
        val mid = args.str("mid").orEmpty().ifBlank { id }
        val text = args.str("text").orEmpty()
        val visible = args.int("visible") ?: 0
        val okFlag = repo.repost(id = id, mid = mid, text = text, visible = visible)
        return if (okFlag) {
            App.notifyPublished()
            ok("已转发微博 $id")
        } else {
            McpToolResult("转发微博 $id 失败", failed = true)
        }
    }

    private suspend fun handlePublishStatus(repo: Repo, args: JsonObject): McpToolResult {
        val text = args.str("text").orEmpty().trim()
        val visible = args.int("visible") ?: 0
        val okFlag = repo.publish(text = text, picIds = emptyList(), visible = visible)
        return if (okFlag) {
            App.notifyPublished()
            ok("新微博发布成功")
        } else {
            McpToolResult("发布微博失败", failed = true)
        }
    }

    private suspend fun handleDeleteStatus(repo: Repo, args: JsonObject): McpToolResult {
        val id = args.str("id").orEmpty()
        val mid = args.str("mid").orEmpty().ifBlank { id }
        val okFlag = repo.deleteStatus(id = id, mid = mid)
        return if (okFlag) {
            App.notifyPublished()
            ok("已删除微博 $id")
        } else {
            McpToolResult("删除微博 $id 失败", failed = true)
        }
    }

    private suspend fun handleDeleteComment(repo: Repo, args: JsonObject): McpToolResult {
        val cid = args.str("cid").orEmpty()
        repo.deleteComment(cid = cid)
        return ok("已删除评论 $cid")
    }

    private suspend fun handleSwitchAccount(repo: Repo, args: JsonObject): McpToolResult {
        val uid = args.str("uid").orEmpty()
        val account = App.store.accounts().firstOrNull { it.uid == uid }
            ?: return McpToolResult("未找到已保存的账号 UID=$uid（可先调用 get_session_status 查看已保存账号）", failed = true)
        withContext(Dispatchers.Main) {
            repo.switchAccount(account)
        }
        return ok("已切换至账号 ${account.name.ifBlank { uid }} (UID $uid)")
    }

    private suspend fun handleNavigateApp(args: JsonObject): McpToolResult {
        val target = args.str("target").orEmpty()
        val okNav = when (target) {
            "main" -> {
                val tab = args.int("tab")
                if (tab != null) McpAppBridge.selectMainTab(tab) else McpAppBridge.pushRoute(Route.Main)
            }
            "detail" -> {
                val id = args.str("id").orEmpty()
                if (id.isBlank()) return McpToolResult("target=detail 必须提供 id", failed = true)
                val mid = args.str("mid").orEmpty().ifBlank { id }
                McpAppBridge.pushRoute(Route.Detail(id = id, mid = mid))
            }
            "profile" -> McpAppBridge.pushRoute(Route.Profile(uid = args.str("uid")))
            "chat" -> {
                val uid = args.str("uid").orEmpty()
                val gid = args.str("gid").orEmpty()
                if (uid.isBlank() && gid.isBlank()) return McpToolResult("target=chat 必须提供 uid 或 gid", failed = true)
                val title = args.str("name").orEmpty().ifBlank { if (gid.isNotBlank()) "群聊 $gid" else "用户 $uid" }
                McpAppBridge.pushRoute(Route.Chat(uid = uid, name = title, gid = gid))
            }
            "messages" -> McpAppBridge.pushRoute(Route.Messages())
            "notifications" -> McpAppBridge.pushRoute(Route.Notifications())
            "topic" -> {
                val name = args.str("name").orEmpty().trim().trim('#')
                if (name.isBlank()) return McpToolResult("target=topic 必须提供 name", failed = true)
                McpAppBridge.pushRoute(Route.Topic(name = name))
            }
            "settings" -> McpAppBridge.pushRoute(Route.Settings)
            "mcp_settings" -> McpAppBridge.pushRoute(Route.McpSettings)
            "accounts" -> McpAppBridge.pushRoute(Route.Accounts)
            "favorites" -> McpAppBridge.pushRoute(Route.Favorites)
            else -> return McpToolResult("不支持的导航目标：$target", failed = true)
        }
        if (!okNav) return McpToolResult("Cobo UI 当前未在前台挂载，无法执行页面导航", failed = true)
        return ok("已导航到 $target · ${McpAppBridge.currentNavSummary()}")
    }

    private suspend fun handleAppAction(args: JsonObject): McpToolResult {
        return when (val action = args.str("action").orEmpty()) {
            "go_back" -> ok(McpAppBridge.goBack())
            "refresh_feed" -> {
                App.requestFeedRefresh()
                ok("已触发信息流刷新")
            }
            "scroll_top" -> {
                App.requestFeedTop(FeedTopAction.RefreshFromTab)
                ok("已触发信息流回到顶部")
            }
            "toast" -> {
                val msg = args.str("message").orEmpty().trim()
                if (msg.isBlank()) return McpToolResult("action=toast 必须提供 message", failed = true)
                App.toast(msg)
                ok("已弹出提示：$msg")
            }
            else -> McpToolResult("不支持的动作：$action", failed = true)
        }
    }

    companion object {
        private fun JsonObject.str(key: String): String? =
            (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull

        private fun JsonObject.int(key: String): Int? =
            (this[key] as? JsonPrimitive)?.intOrNull

        private fun JsonObject.bool(key: String): Boolean? =
            (this[key] as? JsonPrimitive)?.booleanOrNull

        private fun ok(text: String): McpToolResult {
            val trimmed = text.trim()
            val bounded = if (trimmed.length > MAX_OUTPUT_CHARS) {
                "${trimmed.take(MAX_OUTPUT_CHARS)}\n（内容已截断）"
            } else {
                trimmed
            }
            return McpToolResult(bounded.ifEmpty { "操作成功" }, failed = false)
        }

        internal fun cleanText(htmlOrPlain: String, maxChars: Int = MAX_BODY_CHARS): String {
            val plain = stripHtmlToPlainText(htmlOrPlain)
                .replace(Regex("[ \t]+"), " ")
                .replace(Regex("\n{3,}"), "\n\n")
                .trim()
            return if (plain.length > maxChars) "${plain.take(maxChars)}…" else plain
        }

        internal fun formatFeedPage(title: String, page: FeedPage, limit: Int): String = buildString {
            val items = page.items.take(limit)
            appendLine("## $title（${items.size} 条）")
            if (items.isEmpty()) {
                appendLine("暂无内容")
            } else {
                items.forEach { s ->
                    appendLine(formatStatusSummary(s))
                    appendLine()
                }
            }
            if (!page.sinceId.isNullOrBlank()) {
                appendLine("next_cursor: ${page.sinceId}")
            }
        }.trim()

        internal fun formatStatusSummary(s: Status): String = buildString {
            val author = s.user?.let { "${it.name} (UID ${it.id})" } ?: "未知用户"
            val likedMark = if (s.liked) " [已赞]" else ""
            val favMark = if (s.favorited) " [已藏]" else ""
            val mediaParts = buildList {
                if (s.pics.isNotEmpty()) add("图${s.pics.size}")
                if (s.video != null) add("视频")
                if (s.isVote) add("投票")
            }
            val mediaTag = if (mediaParts.isEmpty()) "" else " · ${mediaParts.joinToString("/")}"
            appendLine("### 微博 ${s.id} · $author · ${s.createdAt}$likedMark$favMark")
            appendLine(cleanText(s.textHtml, 600))
            s.retweeted?.let { rt ->
                val rtAuthor = rt.user?.let { "${it.name} (UID ${it.id})" } ?: "原博"
                appendLine("> 转发 $rtAuthor (ID ${rt.id}): ${cleanText(rt.textHtml, 280)}")
            }
            append("互动：转发 ${s.reposts} · 评论 ${s.comments} · 赞 ${s.attitudes}$mediaTag")
        }

        internal fun formatStatusDetail(s: Status): String = buildString {
            val author = s.user?.let { "${it.name} (UID ${it.id})" } ?: "未知用户"
            appendLine("## 微博详情 · ID ${s.id} (mid=${s.mid})")
            appendLine("- 作者：$author")
            appendLine("- 时间：${s.createdAt}${s.source.takeIf { it.isNotBlank() }?.let { " · 来自 $it" }.orEmpty()}${s.region.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()}")
            appendLine("- 互动：转发 ${s.reposts} · 评论 ${s.comments} · 赞 ${s.attitudes} · 已赞=${s.liked} · 已藏=${s.favorited}")
            appendLine()
            appendLine(cleanText(s.textHtml, MAX_BODY_CHARS))
            if (s.pics.isNotEmpty()) {
                appendLine("\n### 配图（${s.pics.size} 张）")
                s.pics.forEachIndexed { i, p ->
                    appendLine("- 图${i + 1}: ${p.large.ifBlank { p.thumb }}")
                }
            }
            s.video?.let { v ->
                appendLine("\n### 视频")
                appendLine("- 标题：${v.title.ifBlank { "微博视频" }} · 时长 ${v.durationSec}s · fid=${v.fid}")
                if (v.url.isNotBlank()) appendLine("- 流地址：${v.url}")
            }
            s.retweeted?.let { rt ->
                val rtAuthor = rt.user?.let { "${it.name} (UID ${it.id})" } ?: "原博"
                appendLine("\n### 被转发原博（ID ${rt.id} · $rtAuthor）")
                appendLine(cleanText(rt.textHtml, 1000))
            }
        }.trim()

        internal fun formatComment(c: Comment): String = buildString {
            val author = c.user?.let { "${it.name} (UID ${it.id})" } ?: "匿名"
            val likedMark = if (c.liked) " [已赞]" else ""
            appendLine("- [cid=${c.id}] $author · ${c.createdAt} · 赞 ${c.likes}$likedMark")
            append("  ${cleanText(c.textHtml, 500)}")
            if (c.replyCount > 0 || c.replies.isNotEmpty()) {
                append("\n  楼中楼(${maxOf(c.replyCount, c.replies.size)}条)：")
                c.replies.take(3).forEach { r ->
                    val rAuthor = r.user?.name ?: "匿名"
                    append("\n    · [cid=${r.id}] $rAuthor: ${cleanText(r.textHtml, 200)}")
                }
            }
        }

        private fun formatHotItem(index: Int, item: HotItem): String {
            val tag = item.label.takeIf { it.isNotBlank() }?.let { " [$it]" }.orEmpty()
            val detail = item.detail.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
            return "$index. ${item.title}$tag$detail"
        }

        private fun formatUsers(title: String, users: List<User>): String = buildString {
            appendLine("## $title（${users.size} 人）")
            users.take(30).forEach { u ->
                val bio = cleanText(u.description, 120)
                appendLine("- ${u.name} (UID ${u.id}) · 粉丝 ${u.followers} · ${if (u.following) "已关注" else "未关注"}${if (bio.isNotBlank()) " · $bio" else ""}")
            }
        }.trim()

        private fun formatTopics(title: String, topics: List<TopicItem>): String = buildString {
            appendLine("## $title（${topics.size} 个）")
            topics.take(30).forEach { t ->
                val meta = listOf(t.desc1, t.desc2).filter { it.isNotBlank() }.joinToString(" · ")
                appendLine("- #${t.title}#${if (meta.isNotBlank()) " ($meta)" else ""}")
            }
        }.trim()

        private fun formatNotificationItem(item: NotificationItem): String = buildString {
            val who = item.user?.let { "${it.name} (UID ${it.id})" } ?: "用户"
            appendLine("- [${item.id}] $who ${item.actionLabel} · ${item.createdAt}${item.commentId.takeIf { it.isNotBlank() }?.let { " · cid=$it" }.orEmpty()}")
            if (item.textHtml.isNotBlank()) {
                appendLine("  ${cleanText(item.textHtml, 300)}")
            }
            item.targetStatus?.let { st ->
                append("  原博(${st.id}): ${cleanText(st.textHtml, 160)}")
            }
        }

        private fun formatConversation(item: MessageItem): String {
            val kind = if (item.isGroup) "群聊 gid=${item.gid}" else "私信 uid=${item.user?.id ?: item.id}"
            val name = item.user?.name?.ifBlank { item.id } ?: item.id
            val unread = if (item.unread > 0) " · 未读 ${item.unread}" else ""
            return "- [$kind] $name · ${item.createdAt}$unread · ${cleanText(item.text, 120)}"
        }
    }
}
