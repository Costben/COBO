package com.cobo.app.screen

import io.github.suqi8.coui.kmp.basic.TwoStageHeaderCollapseMath

/**
 * 主页头部折叠偏移计算（直接委托给 COUI [TwoStageHeaderCollapseMath]）。
 */
object ProfileHeaderCollapseMath {
    /** 上滑（[deltaY] < 0）时消耗可折叠剩余量，返回 `(新折叠高度, 消耗的 Y 位移)`。 */
    fun collapseDelta(
        currentCollapsePx: Float,
        maxCollapsePx: Float,
        deltaY: Float,
    ): Pair<Float, Float> = TwoStageHeaderCollapseMath.collapseDelta(
        currentCollapsePx = currentCollapsePx,
        maxCollapsePx = maxCollapsePx,
        deltaY = deltaY,
    )

    /** 下滑未消耗完的剩余量（[deltaY] > 0）时展开资料头，返回 `(新折叠高度, 消耗的 Y 位移)`。 */
    fun expandDelta(
        currentCollapsePx: Float,
        deltaY: Float,
    ): Pair<Float, Float> = TwoStageHeaderCollapseMath.expandDelta(
        currentCollapsePx = currentCollapsePx,
        deltaY = deltaY,
    )

    /**
     * 两段式展开（[deltaY] > 0）：先恢复吸顶后多滑出屏幕的 [currentTailOffsetPx]，
     * 剩余位移再展开 [currentCollapsePx]，返回 `(新折叠高度, 新尾部偏移, 消耗的 Y 位移)`。
     */
    fun expandTwoStage(
        currentCollapsePx: Float,
        currentTailOffsetPx: Float,
        deltaY: Float,
    ): Triple<Float, Float, Float> = TwoStageHeaderCollapseMath.expandTwoStage(
        currentCollapsePx = currentCollapsePx,
        currentTailOffsetPx = currentTailOffsetPx,
        deltaY = deltaY,
    )

    /**
     * 计算标签栏在距离吸顶最后 [rampPx] 像素内的靠近比例（`0f..1f`），
     * 用于单行顶栏向双行顶栏零下凹过渡；若 [dockCollapsePx] <= 0 则返回 `1f`。
     */
    fun dockFraction(
        headerCollapsePx: Float,
        dockCollapsePx: Float,
        rampPx: Float,
    ): Float = TwoStageHeaderCollapseMath.dockFraction(
        headerCollapsePx = headerCollapsePx,
        dockCollapsePx = dockCollapsePx,
        rampPx = rampPx,
    )

    /**
     * 切回此前已经滚动过的页签（`tabScrollPx > 1f`）时，计算资料头需要自动收起到的目标
     * `(headerCollapsePx, headerTailOffsetPx)`：把已展开的资料头和悬浮分段胶囊平滑顶回吸顶位，
     * 同时保留该页签原本的阅读位置，不再把列表强行归零。
     *
     * 若目标页签本来就在顶部（`tabScrollPx <= 1f`）或资料头已处于不低于目标的折叠态，返回 `null`。
     */
    fun retractTargetForScrolledTab(
        currentCollapsePx: Float,
        currentTailOffsetPx: Float,
        dockCollapsePx: Float,
        tailCollapsePx: Float,
        tabScrollPx: Float,
    ): Pair<Float, Float>? {
        if (tabScrollPx <= 1f) return null
        val targetCollapse = dockCollapsePx.coerceAtLeast(0f)
        val targetTail = tabScrollPx.coerceIn(0f, tailCollapsePx.coerceAtLeast(0f))
        if (currentCollapsePx >= targetCollapse - 1f && currentTailOffsetPx >= targetTail - 1f) {
            return null
        }
        return maxOf(currentCollapsePx, targetCollapse) to maxOf(currentTailOffsetPx, targetTail)
    }

    // C1: 系统栏或资料头几何高度变化时，已吸顶状态需同步贴合新吸顶线与尾偏上限，避免脱开留缝或露出顶部简介。
    fun reconcileOnBoundsChange(
        currentCollapsePx: Float,
        currentTailOffsetPx: Float,
        prevDockCollapsePx: Float,
        prevTailCollapsePx: Float,
        nextDockCollapsePx: Float,
        nextTailCollapsePx: Float,
        tabScrollPx: Float,
    ): Pair<Float, Float> {
        val safeNextDock = nextDockCollapsePx.coerceAtLeast(0f)
        val safeNextTail = nextTailCollapsePx.coerceAtLeast(0f)
        val wasDocked = prevDockCollapsePx > 0f && currentCollapsePx >= prevDockCollapsePx - 1f
        if (wasDocked) {
            val wasTailFull = prevTailCollapsePx > 0f && currentTailOffsetPx >= prevTailCollapsePx - 1f
            val nextTail = if (wasTailFull) {
                safeNextTail
            } else {
                maxOf(currentTailOffsetPx, tabScrollPx).coerceIn(0f, safeNextTail)
            }
            return safeNextDock to nextTail
        }
        return currentCollapsePx.coerceIn(0f, safeNextDock) to
            currentTailOffsetPx.coerceIn(0f, safeNextTail)
    }
}
