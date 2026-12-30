package com.cobo.app.data

import kotlinx.coroutines.CancellationException

internal const val MaxHotLocatePages = 2
internal const val MaxTimeLocatePages = 5
internal const val MaxSubReplyLocatePages = 8

data class CommentLocateRequest(
    val targetCommentId: String,
    val rootCommentId: String = "",
) {
    val isActive: Boolean get() = targetCommentId.isNotBlank()
}

data class CommentLocateMatch(
    val rootIndex: Int,
    val rootComment: Comment,
    val isSubReply: Boolean,
    val subReply: Comment? = null,
)

enum class CommentLocateMissReason {
    Deleted,
    NotFoundOrTooOld,
    CancelledByUser,
    Error,
}

sealed interface CommentLocateOutcome {
    data class FoundInCurrent(val match: CommentLocateMatch) : CommentLocateOutcome
    data class FoundInTime(
        val match: CommentLocateMatch,
        val comments: List<Comment>,
        val maxId: String,
        val maxIdType: Int,
        val nextPage: Int,
        val end: Boolean,
    ) : CommentLocateOutcome
    data class NotFound(val reason: CommentLocateMissReason) : CommentLocateOutcome
}

sealed interface CommentLocateSubReplyOutcome {
    data class Found(val reply: Comment) : CommentLocateSubReplyOutcome
    data class NotFound(val reason: CommentLocateMissReason) : CommentLocateSubReplyOutcome
}

sealed interface CommentLocateVisibility {
    data class Visible(val index: Int) : CommentLocateVisibility
    data object Deleted : CommentLocateVisibility
    data object HiddenByFilterRule : CommentLocateVisibility
    data object HiddenByViewFilter : CommentLocateVisibility
    data object NotPresent : CommentLocateVisibility
}

/**
 * 依据最新评论列表与屏蔽规则判定目标评论的可见索引及不可见原因，
 * 避免异步翻页结束后继续读取协程启动时捕获的旧列表快照。
 */
internal fun resolveLocatedCommentVisibility(
    targetCommentId: String,
    sourceComments: List<Comment>,
    visibleComments: List<Comment>,
    filterRules: ContentFilterRules,
    selfUid: String?,
    isDeleted: (String) -> Boolean = { false },
): CommentLocateVisibility {
    val targetId = targetCommentId.trim()
    if (targetId.isBlank()) return CommentLocateVisibility.NotPresent
    if (isDeleted(targetId)) return CommentLocateVisibility.Deleted
    val visibleIdx = visibleComments.indexOfFirst { it.id == targetId }
    if (visibleIdx >= 0) return CommentLocateVisibility.Visible(visibleIdx)
    val sourceComment = sourceComments.firstOrNull { it.id == targetId }
        ?: return CommentLocateVisibility.NotPresent
    return if (shouldFilterComment(sourceComment, filterRules, selfUid)) {
        CommentLocateVisibility.HiddenByFilterRule
    } else {
        CommentLocateVisibility.HiddenByViewFilter
    }
}

internal fun commentLocateVisibilityToast(
    visibility: CommentLocateVisibility,
    isSubReply: Boolean,
): String? = when (visibility) {
    is CommentLocateVisibility.Visible -> null
    CommentLocateVisibility.Deleted -> "该评论已删除"
    CommentLocateVisibility.HiddenByFilterRule -> "目标评论已被屏蔽规则隐藏"
    CommentLocateVisibility.HiddenByViewFilter -> "目标评论已被当前筛选隐藏"
    CommentLocateVisibility.NotPresent -> if (isSubReply) {
        "未找到对应回复，可能已删除或较早"
    } else {
        "未找到对应评论，可能已删除或较早"
    }
}

/**
 * 详情页 LazyColumn 中指定可见主评论所在的条目索引。
 * 非分栏模式下前面依次为可选归档横幅、主贴卡片、可选编辑记录与评论分组头；
 * 横屏分栏右侧仅含评论分组头。
 */
internal fun detailCommentItemIndex(
    isSplitLandscape: Boolean,
    hasArchiveBanner: Boolean,
    hasEditHistory: Boolean,
    visibleCommentIndex: Int,
): Int {
    val safeIndex = visibleCommentIndex.coerceAtLeast(0)
    return if (isSplitLandscape) {
        1 + safeIndex
    } else {
        (if (hasArchiveBanner) 1 else 0) + detailSectionHeaderIndex(hasEditHistory) + 1 + safeIndex
    }
}

/** 评论详情覆盖层 LazyColumn 中指定可见子回复的条目索引（前两项为根评论卡片与子回复标题栏）。 */
internal fun subReplyLazyIndex(visibleReplyIndex: Int): Int =
    2 + visibleReplyIndex.coerceAtLeast(0)

/**
 * 在主评论列表中匹配目标评论（或子回复所属根评论）：
 * 1. 优先精确匹配顶层评论（含平铺时间流）；
 * 2. 其次在各根评论的预览楼中楼里精确匹配目标子回复；
 * 3. 再按 `rootCommentId` 匹配顶层根评论（用于子回复未出现在预览里）；
 * 4. 最后回落检查 `rootCommentId` 是否落在某根评论的预览楼中楼中。
 */
internal fun findCommentLocateMatch(
    comments: List<Comment>,
    request: CommentLocateRequest,
): CommentLocateMatch? {
    val targetId = request.targetCommentId.trim()
    if (targetId.isBlank()) return null

    val directIdx = comments.indexOfFirst { it.id == targetId }
    if (directIdx >= 0) {
        val comment = comments[directIdx]
        return CommentLocateMatch(
            rootIndex = directIdx,
            rootComment = comment,
            isSubReply = false,
            subReply = comment,
        )
    }

    for (i in comments.indices) {
        val root = comments[i]
        val sub = root.replies.firstOrNull { it.id == targetId }
        if (sub != null) {
            return CommentLocateMatch(
                rootIndex = i,
                rootComment = root,
                isSubReply = true,
                subReply = sub,
            )
        }
    }

    val rootId = request.rootCommentId.trim()
    if (rootId.isNotBlank() && rootId != targetId) {
        val rootIdx = comments.indexOfFirst { it.id == rootId }
        if (rootIdx >= 0) {
            return CommentLocateMatch(
                rootIndex = rootIdx,
                rootComment = comments[rootIdx],
                isSubReply = true,
                subReply = null,
            )
        }

        for (i in comments.indices) {
            val root = comments[i]
            if (root.replies.any { it.id == rootId }) {
                return CommentLocateMatch(
                    rootIndex = i,
                    rootComment = root,
                    isSubReply = true,
                    subReply = null,
                )
            }
        }
    }

    return null
}

/**
 * 有界翻页定位目标评论：先检查已加载列表，再按需补翻少量热评页；
 * 仍未命中且当前处于热评时，静默探测按时间排序的前若干页（不破坏原热评列表，仅命中后替换）。
 */
internal suspend fun locateCommentAcrossPages(
    request: CommentLocateRequest,
    initialComments: List<Comment>,
    initialMaxId: String?,
    initialMaxIdType: Int,
    initialEnd: Boolean,
    currentSort: CommentSort,
    maxHotPages: Int = MaxHotLocatePages,
    maxTimePages: Int = MaxTimeLocatePages,
    isDeleted: (String) -> Boolean = { false },
    isCancelledByUser: () -> Boolean = { false },
    fetchPage: suspend (sort: CommentSort, maxId: String?, maxIdType: Int, page: Int) -> CommentPage,
    onAppendHotPage: (CommentPage, Boolean) -> Unit = { _, _ -> },
): CommentLocateOutcome {
    if (!request.isActive) return CommentLocateOutcome.NotFound(CommentLocateMissReason.NotFoundOrTooOld)
    if (isDeleted(request.targetCommentId)) return CommentLocateOutcome.NotFound(CommentLocateMissReason.Deleted)
    if (isCancelledByUser()) return CommentLocateOutcome.NotFound(CommentLocateMissReason.CancelledByUser)

    findCommentLocateMatch(initialComments, request)?.let {
        return CommentLocateOutcome.FoundInCurrent(it)
    }

    var hadError = false

    if (currentSort == CommentSort.Hot) {
        val hotAccum = initialComments.toMutableList()
        val hotIds = hotAccum.mapTo(HashSet()) { it.id }
        val seenHotCursors = HashSet<String>()
        var cursor = initialMaxId?.takeIf { it.isNotBlank() && it != "0" }
        var cursorType = initialMaxIdType
        var hotEnd = initialEnd || cursor == null
        var extraHotFetched = 0
        val extraHotLimit = (maxHotPages - 1).coerceAtLeast(0)
        while (!hotEnd && extraHotFetched < extraHotLimit) {
            if (isCancelledByUser()) return CommentLocateOutcome.NotFound(CommentLocateMissReason.CancelledByUser)
            val currentCursor = cursor ?: break
            if (!seenHotCursors.add(currentCursor)) {
                hotEnd = true
                break
            }
            val page = try {
                fetchPage(CommentSort.Hot, currentCursor, cursorType, extraHotFetched + 2)
            } catch (c: CancellationException) {
                throw c
            } catch (_: Throwable) {
                hadError = true
                break
            }
            if (isCancelledByUser()) return CommentLocateOutcome.NotFound(CommentLocateMissReason.CancelledByUser)
            extraHotFetched++
            var newAdded = 0
            page.items.forEach {
                if (hotIds.add(it.id)) {
                    hotAccum.add(it)
                    newAdded++
                }
            }
            val nextCursor = page.maxId.takeIf { it.isNotBlank() && it != "0" }
            hotEnd = page.items.isEmpty() || newAdded == 0 || nextCursor == null || nextCursor in seenHotCursors
            onAppendHotPage(page, hotEnd)
            findCommentLocateMatch(hotAccum, request)?.let {
                return CommentLocateOutcome.FoundInCurrent(it)
            }
            cursor = nextCursor
            cursorType = page.maxIdType
        }
    }

    if (isCancelledByUser()) return CommentLocateOutcome.NotFound(CommentLocateMissReason.CancelledByUser)

    val timeAccum = ArrayList<Comment>()
    val timeIds = HashSet<String>()
    val seenTimeCursors = HashSet<String>()
    var timeCursor: String? = null
    var timeCursorType = 0
    var pageNum = 1
    var timeEnd = false
    var timePagesFetched = 0
    val timeLimit = maxTimePages.coerceAtLeast(0)
    while (!timeEnd && timePagesFetched < timeLimit) {
        if (isCancelledByUser()) return CommentLocateOutcome.NotFound(CommentLocateMissReason.CancelledByUser)
        val page = try {
            fetchPage(CommentSort.Time, timeCursor, timeCursorType, pageNum)
        } catch (c: CancellationException) {
            throw c
        } catch (_: Throwable) {
            hadError = true
            break
        }
        if (isCancelledByUser()) return CommentLocateOutcome.NotFound(CommentLocateMissReason.CancelledByUser)
        timePagesFetched++
        var newAdded = 0
        page.items.forEach {
            if (timeIds.add(it.id)) {
                timeAccum.add(it)
                newAdded++
            }
        }
        val nextCursor = page.maxId.takeIf { it.isNotBlank() && it != "0" }
        val nextCursorRepeated = nextCursor != null && !seenTimeCursors.add(nextCursor)
        val hasNextPageNum = page.nextPage > pageNum
        timeEnd = page.items.isEmpty() || newAdded == 0 || nextCursorRepeated || (nextCursor == null && !hasNextPageNum)
        findCommentLocateMatch(timeAccum, request)?.let { match ->
            return CommentLocateOutcome.FoundInTime(
                match = match,
                comments = timeAccum,
                maxId = page.maxId,
                maxIdType = page.maxIdType,
                nextPage = page.nextPage,
                end = timeEnd,
            )
        }
        timeCursor = nextCursor
        timeCursorType = page.maxIdType
        pageNum = if (hasNextPageNum) page.nextPage else pageNum + 1
    }

    return CommentLocateOutcome.NotFound(
        if (hadError && timeAccum.isEmpty()) CommentLocateMissReason.Error else CommentLocateMissReason.NotFoundOrTooOld,
    )
}

/** 在楼中楼详情页内有界翻页查找目标子回复，防止无限翻页或覆盖用户手动滚动。 */
internal suspend fun locateSubReplyInThread(
    targetCommentId: String,
    maxPages: Int = MaxSubReplyLocatePages,
    isDeleted: (String) -> Boolean = { false },
    isCancelledByUser: () -> Boolean = { false },
    currentReplies: () -> List<Comment>,
    currentEnd: () -> Boolean,
    fetchNextPage: suspend () -> Boolean,
): CommentLocateSubReplyOutcome {
    val targetId = targetCommentId.trim()
    if (targetId.isBlank()) return CommentLocateSubReplyOutcome.NotFound(CommentLocateMissReason.NotFoundOrTooOld)
    if (isDeleted(targetId)) return CommentLocateSubReplyOutcome.NotFound(CommentLocateMissReason.Deleted)
    if (isCancelledByUser()) return CommentLocateSubReplyOutcome.NotFound(CommentLocateMissReason.CancelledByUser)

    currentReplies().firstOrNull { it.id == targetId }?.let {
        return CommentLocateSubReplyOutcome.Found(it)
    }

    var hadError = false
    var fetched = 0
    val limit = maxPages.coerceAtLeast(0)
    while (!currentEnd() && fetched < limit) {
        if (isCancelledByUser()) return CommentLocateSubReplyOutcome.NotFound(CommentLocateMissReason.CancelledByUser)
        val beforeCount = currentReplies().size
        val ok = try {
            fetchNextPage()
        } catch (c: CancellationException) {
            throw c
        } catch (_: Throwable) {
            hadError = true
            break
        }
        if (isCancelledByUser()) return CommentLocateSubReplyOutcome.NotFound(CommentLocateMissReason.CancelledByUser)
        if (!ok) {
            hadError = true
            break
        }
        fetched++
        val after = currentReplies()
        after.firstOrNull { it.id == targetId }?.let {
            return CommentLocateSubReplyOutcome.Found(it)
        }
        if (after.size <= beforeCount) break
    }

    return CommentLocateSubReplyOutcome.NotFound(
        if (hadError) CommentLocateMissReason.Error else CommentLocateMissReason.NotFoundOrTooOld,
    )
}
