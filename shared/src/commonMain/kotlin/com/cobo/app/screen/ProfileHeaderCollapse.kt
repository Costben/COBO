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
}
