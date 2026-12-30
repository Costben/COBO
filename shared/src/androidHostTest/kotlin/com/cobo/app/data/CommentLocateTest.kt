package com.cobo.app.data

import com.cobo.app.screen.SubReplySort
import com.cobo.app.screen.detailRouteForNotification
import com.cobo.app.screen.visibleSubReplies
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CommentLocateTest {

    private fun comment(
        id: String,
        replies: List<Comment> = emptyList(),
        reply: Comment? = null,
    ): Comment = Comment(
        id = id,
        textHtml = "comment-$id",
        user = null,
        createdAt = "Wed Nov 19 19:00:00 +0800 2026",
        likes = 0,
        reply = reply,
        replies = replies,
        replyCount = replies.size,
    )

    private fun status(id: String, mid: String = ""): Status = Status(
        id = id,
        mid = mid,
        textHtml = "status-$id",
        createdAt = "Wed Nov 19 19:00:00 +0800 2026",
        source = "Android",
        user = null,
    )

    @Test
    fun detailRouteForNotificationPassesCommentAndRootIdsAndPreservesStatusOnlyRoute() {
        val subNotif = NotificationItem(
            id = "n1",
            user = null,
            createdAt = "",
            actionLabel = "回复了你的评论",
            textHtml = "hi",
            commentId = "c200",
            rootCommentId = "c100",
        )
        val subRoute = detailRouteForNotification(subNotif, status(id = "s1", mid = ""))
        assertEquals("s1", subRoute.id)
        assertEquals("s1", subRoute.mid)
        assertEquals(DetailInitialSection.Comments, subRoute.initialSection)
        assertEquals("c200", subRoute.targetCommentId)
        assertEquals("c100", subRoute.targetRootCommentId)

        val selfRootNotif = subNotif.copy(commentId = "c100", rootCommentId = "c100")
        val selfRootRoute = detailRouteForNotification(selfRootNotif, status(id = "s1", mid = "m1"))
        assertEquals("m1", selfRootRoute.mid)
        assertEquals(DetailInitialSection.Comments, selfRootRoute.initialSection)
        assertEquals("c100", selfRootRoute.targetCommentId)
        assertEquals("", selfRootRoute.targetRootCommentId)

        val statusLikeNotif = subNotif.copy(actionLabel = "赞了你的微博", commentId = "", rootCommentId = "")
        val statusLikeRoute = detailRouteForNotification(statusLikeNotif, status(id = "s2", mid = "m2"))
        assertEquals(DetailInitialSection.Body, statusLikeRoute.initialSection)
        assertEquals("", statusLikeRoute.targetCommentId)
        assertEquals("", statusLikeRoute.targetRootCommentId)
    }

    @Test
    fun findCommentLocateMatchCoversTopLevelSubReplyRootFallbackAndIgnoresQuotedReply() {
        val sub1 = comment("c101")
        val sub2 = comment("c102")
        val root1 = comment("c100", replies = listOf(sub1, sub2))
        val root2 = comment("c200", reply = comment("c300"))
        val list = listOf(root1, root2)

        assertNull(findCommentLocateMatch(list, CommentLocateRequest("")))

        val direct = findCommentLocateMatch(list, CommentLocateRequest("c200"))
        assertNotNull(direct)
        assertEquals(1, direct!!.rootIndex)
        assertFalse(direct.isSubReply)

        val subHitNoRoot = findCommentLocateMatch(list, CommentLocateRequest("c102"))
        assertNotNull(subHitNoRoot)
        assertEquals(0, subHitNoRoot!!.rootIndex)
        assertEquals("c100", subHitNoRoot.rootComment.id)
        assertTrue(subHitNoRoot.isSubReply)
        assertEquals("c102", subHitNoRoot.subReply?.id)

        val rootFallback = findCommentLocateMatch(list, CommentLocateRequest("c199", rootCommentId = "c100"))
        assertNotNull(rootFallback)
        assertEquals(0, rootFallback!!.rootIndex)
        assertEquals("c100", rootFallback.rootComment.id)
        assertTrue(rootFallback.isSubReply)
        assertNull(rootFallback.subReply)

        val nestedRootFallback = findCommentLocateMatch(list, CommentLocateRequest("c199", rootCommentId = "c101"))
        assertNotNull(nestedRootFallback)
        assertEquals(0, nestedRootFallback!!.rootIndex)
        assertEquals("c100", nestedRootFallback.rootComment.id)
        assertTrue(nestedRootFallback.isSubReply)

        // 仅在引用块 `reply` 中出现的评论 ID 不应误判为命中
        assertNull(findCommentLocateMatch(list, CommentLocateRequest("c300")))
    }

    @Test
    fun detailCommentAndSubReplyIndicesAccountForHeadersAndSplitMode() {
        assertEquals(2, detailCommentItemIndex(isSplitLandscape = false, hasArchiveBanner = false, hasEditHistory = false, visibleCommentIndex = 0))
        assertEquals(5, detailCommentItemIndex(isSplitLandscape = false, hasArchiveBanner = false, hasEditHistory = true, visibleCommentIndex = 2))
        assertEquals(4, detailCommentItemIndex(isSplitLandscape = false, hasArchiveBanner = true, hasEditHistory = false, visibleCommentIndex = 1))
        assertEquals(3, detailCommentItemIndex(isSplitLandscape = true, hasArchiveBanner = true, hasEditHistory = true, visibleCommentIndex = 2))
        assertEquals(2, subReplyLazyIndex(0))
        assertEquals(6, subReplyLazyIndex(4))
    }

    @Test
    fun locateCommentAcrossPagesFindsInHotAndThenFallsBackToTime() = runBlocking {
        val hotPage1 = listOf(comment("h1"), comment("h2"))
        val hotAppended = mutableListOf<String>()

        val hotHit = locateCommentAcrossPages(
            request = CommentLocateRequest("h3"),
            initialComments = hotPage1,
            initialMaxId = "hc2",
            initialMaxIdType = 0,
            initialEnd = false,
            currentSort = CommentSort.Hot,
            fetchPage = { sort, maxId, _, _ ->
                assertEquals(CommentSort.Hot, sort)
                assertEquals("hc2", maxId)
                CommentPage(items = listOf(comment("h3")), maxId = "hc3", maxIdType = 0)
            },
            onAppendHotPage = { page, _ -> hotAppended.addAll(page.items.map { it.id }) },
        )
        assertTrue(hotHit is CommentLocateOutcome.FoundInCurrent)
        assertEquals("h3", (hotHit as CommentLocateOutcome.FoundInCurrent).match.rootComment.id)
        assertEquals(listOf("h3"), hotAppended)

        val calls = mutableListOf<Pair<CommentSort, String>>()
        val timeHit = locateCommentAcrossPages(
            request = CommentLocateRequest("t99", rootCommentId = "t90"),
            initialComments = hotPage1,
            initialMaxId = "hc2",
            initialMaxIdType = 0,
            initialEnd = false,
            currentSort = CommentSort.Hot,
            maxHotPages = 2,
            maxTimePages = 4,
            fetchPage = { sort, maxId, _, page ->
                calls.add(sort to "${maxId.orEmpty()}#$page")
                when (sort) {
                    CommentSort.Hot -> CommentPage(items = listOf(comment("h3")), maxId = "hc3", maxIdType = 0)
                    CommentSort.Time -> if (page == 1) {
                        CommentPage(items = listOf(comment("t100")), maxId = "dc:10", maxIdType = 0, nextPage = 2)
                    } else {
                        CommentPage(items = listOf(comment("t90", replies = listOf(comment("t99")))), maxId = "", maxIdType = 0, nextPage = 0)
                    }
                }
            },
        )
        assertTrue(timeHit is CommentLocateOutcome.FoundInTime)
        val found = timeHit as CommentLocateOutcome.FoundInTime
        assertEquals("t90", found.match.rootComment.id)
        assertTrue(found.match.isSubReply)
        assertEquals("t99", found.match.subReply?.id)
        assertEquals(listOf("t100", "t90"), found.comments.map { it.id })
        assertTrue(found.end)
        assertEquals(
            listOf(
                CommentSort.Hot to "hc2#2",
                CommentSort.Time to "#1",
                CommentSort.Time to "dc:10#2",
            ),
            calls,
        )
    }

    @Test
    fun locateCommentAcrossPagesStopsOnDuplicateCursorMaxPagesDeletedCancelAndError() = runBlocking {
        var fetchCount = 0
        val duplicateStop = locateCommentAcrossPages(
            request = CommentLocateRequest("missing"),
            initialComments = listOf(comment("h1")),
            initialMaxId = "loop",
            initialMaxIdType = 0,
            initialEnd = false,
            currentSort = CommentSort.Hot,
            maxHotPages = 3,
            maxTimePages = 5,
            fetchPage = { sort, _, _, _ ->
                fetchCount++
                if (sort == CommentSort.Hot) {
                    CommentPage(items = listOf(comment("h2")), maxId = "loop", maxIdType = 0)
                } else {
                    CommentPage(items = listOf(comment("t1")), maxId = "dc:same", maxIdType = 0, nextPage = 2)
                }
            },
        )
        assertEquals(CommentLocateOutcome.NotFound(CommentLocateMissReason.NotFoundOrTooOld), duplicateStop)
        // 热评第 2 页重复游标立即停，时间流重复游标第 2 页也立即停，共最多 3 次请求
        assertEquals(3, fetchCount)

        var boundedCount = 0
        val maxPageStop = locateCommentAcrossPages(
            request = CommentLocateRequest("never"),
            initialComments = emptyList(),
            initialMaxId = null,
            initialMaxIdType = 0,
            initialEnd = true,
            currentSort = CommentSort.Hot,
            maxTimePages = 3,
            fetchPage = { _, _, _, page ->
                boundedCount++
                CommentPage(items = listOf(comment("m$page")), maxId = "", maxIdType = 0, nextPage = page + 1)
            },
        )
        assertEquals(CommentLocateOutcome.NotFound(CommentLocateMissReason.NotFoundOrTooOld), maxPageStop)
        assertEquals(3, boundedCount)

        var deletedCalls = 0
        val deletedOut = locateCommentAcrossPages(
            request = CommentLocateRequest("del1"),
            initialComments = listOf(comment("del1")),
            initialMaxId = null,
            initialMaxIdType = 0,
            initialEnd = true,
            currentSort = CommentSort.Hot,
            isDeleted = { it == "del1" },
            fetchPage = { _, _, _, _ ->
                deletedCalls++
                CommentPage(emptyList(), "", 0)
            },
        )
        assertEquals(CommentLocateOutcome.NotFound(CommentLocateMissReason.Deleted), deletedOut)
        assertEquals(0, deletedCalls)

        val cancelledOut = locateCommentAcrossPages(
            request = CommentLocateRequest("c9"),
            initialComments = emptyList(),
            initialMaxId = "hc",
            initialMaxIdType = 0,
            initialEnd = false,
            currentSort = CommentSort.Hot,
            isCancelledByUser = { true },
            fetchPage = { _, _, _, _ -> error("should not fetch") },
        )
        assertEquals(CommentLocateOutcome.NotFound(CommentLocateMissReason.CancelledByUser), cancelledOut)

        val errorOut = locateCommentAcrossPages(
            request = CommentLocateRequest("c9"),
            initialComments = emptyList(),
            initialMaxId = null,
            initialMaxIdType = 0,
            initialEnd = true,
            currentSort = CommentSort.Hot,
            fetchPage = { _, _, _, _ -> throw RuntimeException("network down") },
        )
        assertEquals(CommentLocateOutcome.NotFound(CommentLocateMissReason.Error), errorOut)
    }

    @Test
    fun locateSubReplyInThreadHandlesHitPaginationNoGrowthAndDeleted() = runBlocking {
        val initial = mutableListOf(comment("r1"))
        val immediate = locateSubReplyInThread(
            targetCommentId = "r1",
            currentReplies = { initial },
            currentEnd = { false },
            fetchNextPage = { error("should not fetch") },
        )
        assertTrue(immediate is CommentLocateSubReplyOutcome.Found)
        assertEquals("r1", (immediate as CommentLocateSubReplyOutcome.Found).reply.id)

        val list = mutableListOf(comment("r1"))
        var pages = 0
        val pagedHit = locateSubReplyInThread(
            targetCommentId = "r3",
            maxPages = 4,
            currentReplies = { list },
            currentEnd = { false },
            fetchNextPage = {
                pages++
                if (pages == 1) list.add(comment("r2"))
                if (pages == 2) list.add(comment("r3"))
                true
            },
        )
        assertTrue(pagedHit is CommentLocateSubReplyOutcome.Found)
        assertEquals(2, pages)

        val stalled = mutableListOf(comment("r1"))
        var stallPages = 0
        val stallOut = locateSubReplyInThread(
            targetCommentId = "missing",
            maxPages = 5,
            currentReplies = { stalled },
            currentEnd = { false },
            fetchNextPage = {
                stallPages++
                true
            },
        )
        assertEquals(CommentLocateSubReplyOutcome.NotFound(CommentLocateMissReason.NotFoundOrTooOld), stallOut)
        assertEquals(1, stallPages)

        val deleted = locateSubReplyInThread(
            targetCommentId = "gone",
            isDeleted = { it == "gone" },
            currentReplies = { emptyList() },
            currentEnd = { false },
            fetchNextPage = { error("should not fetch") },
        )
        assertEquals(CommentLocateSubReplyOutcome.NotFound(CommentLocateMissReason.Deleted), deleted)
    }

    @Test
    fun resolveLocatedCommentVisibilityDistinguishesVisibleDeletedFilterRuleViewFilterAndMissing() {
        val op = User(id = "op", name = "OP", avatar = "")
        val other = User(id = "u1", name = "User1", avatar = "")
        val blocked = User(id = "u_blocked", name = "Blocked", avatar = "")
        val r1 = Comment("r1", "first", other, "Wed Nov 19 19:00:00 +0800 2026", 1)
        val r2 = Comment("r2", "reply from other", other, "Wed Nov 19 19:01:00 +0800 2026", 2)
        val rBlocked = Comment("r3", "spoiler text", blocked, "Wed Nov 19 19:02:00 +0800 2026", 3)
        val rOp = Comment("r4", "author reply", op, "Wed Nov 19 19:03:00 +0800 2026", 4)
        val allReplies = listOf(r1, r2, rBlocked, rOp)

        val noRules = ContentFilterRules(applyToComments = false)
        // 即使初始预览列表不含 r2，只要最新可见列表包含 r2，应返回真实索引且不弹提示
        val liveNoFilter = visibleSubReplies(
            rawReplies = allReplies,
            sort = SubReplySort.Old,
            subFilter = CommentFilterState(),
            postAuthorUid = "op",
            filterRules = noRules,
            selfUid = null,
            isDeleted = { false },
        )
        val visR2 = resolveLocatedCommentVisibility("r2", allReplies, liveNoFilter, noRules, null)
        assertEquals(CommentLocateVisibility.Visible(1), visR2)
        assertNull(commentLocateVisibilityToast(visR2, isSubReply = true))

        // 真正命中屏蔽规则时才返回 HiddenByFilterRule 并提示屏蔽规则隐藏
        val muteRules = ContentFilterRules(
            mutedUsers = listOf(MutedUser(uid = "u_blocked", mode = MuteUserMode.All)),
            applyToComments = true,
        )
        val liveMuted = visibleSubReplies(
            rawReplies = allReplies,
            sort = SubReplySort.Old,
            subFilter = CommentFilterState(),
            postAuthorUid = "op",
            filterRules = muteRules,
            selfUid = null,
            isDeleted = { false },
        )
        val visBlocked = resolveLocatedCommentVisibility("r3", allReplies, liveMuted, muteRules, null)
        assertEquals(CommentLocateVisibility.HiddenByFilterRule, visBlocked)
        assertEquals("目标评论已被屏蔽规则隐藏", commentLocateVisibilityToast(visBlocked, isSubReply = true))

        // 被「仅看博主」等视图筛选隐藏时不应误报屏蔽规则
        val authorOnly = CommentFilterState(authorOnly = true)
        val liveAuthorOnly = visibleSubReplies(
            rawReplies = allReplies,
            sort = SubReplySort.Old,
            subFilter = authorOnly,
            postAuthorUid = "op",
            filterRules = noRules,
            selfUid = null,
            isDeleted = { false },
        )
        val visFiltered = resolveLocatedCommentVisibility("r2", allReplies, liveAuthorOnly, noRules, null)
        assertEquals(CommentLocateVisibility.HiddenByViewFilter, visFiltered)
        assertEquals("目标评论已被当前筛选隐藏", commentLocateVisibilityToast(visFiltered, isSubReply = true))

        // 已删除评论优先返回 Deleted
        val visDeleted = resolveLocatedCommentVisibility(
            targetCommentId = "r2",
            sourceComments = allReplies,
            visibleComments = emptyList(),
            filterRules = muteRules,
            selfUid = null,
            isDeleted = { it == "r2" },
        )
        assertEquals(CommentLocateVisibility.Deleted, visDeleted)
        assertEquals("该评论已删除", commentLocateVisibilityToast(visDeleted, isSubReply = false))

        // 目标不在当前源列表（如并发切排序）时返回 NotPresent，不应误报屏蔽规则
        val visMissing = resolveLocatedCommentVisibility("missing", allReplies, liveNoFilter, noRules, null)
        assertEquals(CommentLocateVisibility.NotPresent, visMissing)
        assertEquals("未找到对应回复，可能已删除或较早", commentLocateVisibilityToast(visMissing, isSubReply = true))
        assertEquals("未找到对应评论，可能已删除或较早", commentLocateVisibilityToast(visMissing, isSubReply = false))
    }
}
