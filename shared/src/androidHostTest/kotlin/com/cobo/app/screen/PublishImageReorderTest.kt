package com.cobo.app.screen

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class PublishImageReorderTest {

    private val cellSize = 100f
    private val spacing = 6f
    private val step = cellSize + spacing // 106f

    @Test
    fun movePublishGridItem_shiftsAndPreservesRelativeOrder() {
        val items = listOf("a", "b", "c", "d", "e")

        assertEquals(listOf("b", "c", "a", "d", "e"), movePublishGridItem(items, 0, 2))
        assertEquals(listOf("a", "d", "b", "c", "e"), movePublishGridItem(items, 3, 1))
        assertEquals(listOf("b", "a", "c", "d", "e"), movePublishGridItem(items, 0, 1))
        assertEquals(listOf("b", "c", "d", "e", "a"), movePublishGridItem(items, 0, 4))
    }

    @Test
    fun movePublishGridItem_guardsOutOfBoundsAndSingleItem() {
        val items = listOf("a", "b", "c")

        assertSame(items, movePublishGridItem(items, -1, 1))
        assertSame(items, movePublishGridItem(items, 0, 3)) // "+" placeholder index
        assertSame(items, movePublishGridItem(items, 3, 0))
        assertSame(items, movePublishGridItem(items, 1, 1))

        val single = listOf("only")
        assertSame(single, movePublishGridItem(single, 0, 0))
        assertSame(single, movePublishGridItem(single, 0, 1))

        val empty = emptyList<String>()
        assertSame(empty, movePublishGridItem(empty, 0, 0))
    }

    @Test
    fun hitTestPublishImageIndex_excludesSingleItemGapsAndAddSlot() {
        // 单图禁用拖拽
        assertNull(hitTestPublishImageIndex(50f, 50f, itemCount = 1, cellSize, spacing))

        // 4 张图：row 0 为 0,1,2，row 1 为 3,+ ,空
        assertEquals(0, hitTestPublishImageIndex(50f, 50f, itemCount = 4, cellSize, spacing))
        assertEquals(2, hitTestPublishImageIndex(2 * step + 10f, 10f, itemCount = 4, cellSize, spacing))
        assertEquals(3, hitTestPublishImageIndex(20f, step + 20f, itemCount = 4, cellSize, spacing))

        // "+" 占位格与空白区域不可起拖
        assertNull(hitTestPublishImageIndex(step + 50f, step + 50f, itemCount = 4, cellSize, spacing))
        assertNull(hitTestPublishImageIndex(2 * step + 50f, step + 50f, itemCount = 4, cellSize, spacing))

        // 落在间距或负坐标不触发
        assertNull(hitTestPublishImageIndex(103f, 50f, itemCount = 4, cellSize, spacing))
        assertNull(hitTestPublishImageIndex(50f, 103f, itemCount = 4, cellSize, spacing))
        assertNull(hitTestPublishImageIndex(-1f, 50f, itemCount = 4, cellSize, spacing))
        assertNull(hitTestPublishImageIndex(50f, -1f, itemCount = 4, cellSize, spacing))
        assertNull(hitTestPublishImageIndex(50f, 50f, itemCount = 4, cellSizePx = 0f, spacing))
    }

    @Test
    fun resolvePublishGridTargetIndex_appliesHysteresisWithoutOscillation() {
        // slot 0 中心 x=50，slot 1 中心 x=156，中点 x=103
        // hysteresis = 106 * 0.18 = 19.08 => d(0) - d(1) = 2x - 206 > 19.08 => x > 112.54
        assertEquals(
            0,
            resolvePublishGridTargetIndex(
                pointerX = 103f,
                pointerY = 50f,
                currentIndex = 0,
                itemCount = 4,
                maxCount = 9,
                cellSizePx = cellSize,
                spacingPx = spacing,
            ),
        )
        assertEquals(
            0,
            resolvePublishGridTargetIndex(
                pointerX = 112f,
                pointerY = 50f,
                currentIndex = 0,
                itemCount = 4,
                maxCount = 9,
                cellSizePx = cellSize,
                spacingPx = spacing,
            ),
        )
        assertEquals(
            1,
            resolvePublishGridTargetIndex(
                pointerX = 113f,
                pointerY = 50f,
                currentIndex = 0,
                itemCount = 4,
                maxCount = 9,
                cellSizePx = cellSize,
                spacingPx = spacing,
            ),
        )

        // 换到 slot 1 后，手指轻微回抖到中点左侧（如 x=98）仍应留在 slot 1
        assertEquals(
            1,
            resolvePublishGridTargetIndex(
                pointerX = 98f,
                pointerY = 50f,
                currentIndex = 1,
                itemCount = 4,
                maxCount = 9,
                cellSizePx = cellSize,
                spacingPx = spacing,
            ),
        )
        // 继续明显左移越过回切阈值（x < 93.46）才切回 slot 0
        assertEquals(
            0,
            resolvePublishGridTargetIndex(
                pointerX = 93f,
                pointerY = 50f,
                currentIndex = 1,
                itemCount = 4,
                maxCount = 9,
                cellSizePx = cellSize,
                spacingPx = spacing,
            ),
        )
    }

    @Test
    fun resolvePublishGridTargetIndex_supportsVerticalDiagonalAndAddSlotExclusion() {
        // 4 张图：slot 4 是 "+"，slot 5 是空白，拖到其上不换位
        assertEquals(
            3,
            resolvePublishGridTargetIndex(
                pointerX = step + 50f,
                pointerY = step + 50f,
                currentIndex = 3,
                itemCount = 4,
                maxCount = 9,
                cellSizePx = cellSize,
                spacingPx = spacing,
            ),
        )
        assertEquals(
            0,
            resolvePublishGridTargetIndex(
                pointerX = step + 50f,
                pointerY = step + 50f,
                currentIndex = 0,
                itemCount = 4,
                maxCount = 9,
                cellSizePx = cellSize,
                spacingPx = spacing,
            ),
        )
        assertEquals(
            3,
            resolvePublishGridTargetIndex(
                pointerX = 2 * step + 50f,
                pointerY = step + 50f,
                currentIndex = 3,
                itemCount = 4,
                maxCount = 9,
                cellSizePx = cellSize,
                spacingPx = spacing,
            ),
        )

        // 满 9 图时可正常垂直及对角线重排到 slot 4 与 slot 8
        assertEquals(
            4,
            resolvePublishGridTargetIndex(
                pointerX = step + 50f,
                pointerY = step + 50f,
                currentIndex = 0,
                itemCount = 9,
                maxCount = 9,
                cellSizePx = cellSize,
                spacingPx = spacing,
            ),
        )
        assertEquals(
            8,
            resolvePublishGridTargetIndex(
                pointerX = 2 * step + 90f,
                pointerY = 2 * step + 90f,
                currentIndex = 0,
                itemCount = 9,
                maxCount = 9,
                cellSizePx = cellSize,
                spacingPx = spacing,
            ),
        )

        // 越界拖到首行右侧之外仍可贴边落到列 2
        assertEquals(
            2,
            resolvePublishGridTargetIndex(
                pointerX = 400f,
                pointerY = 50f,
                currentIndex = 0,
                itemCount = 3,
                maxCount = 9,
                cellSizePx = cellSize,
                spacingPx = spacing,
            ),
        )

        // 单图与非法索引直接返回当前索引
        assertEquals(
            0,
            resolvePublishGridTargetIndex(
                pointerX = 200f,
                pointerY = 50f,
                currentIndex = 0,
                itemCount = 1,
                maxCount = 9,
                cellSizePx = cellSize,
                spacingPx = spacing,
            ),
        )
        assertEquals(
            -1,
            resolvePublishGridTargetIndex(
                pointerX = 50f,
                pointerY = 50f,
                currentIndex = -1,
                itemCount = 4,
                maxCount = 9,
                cellSizePx = cellSize,
                spacingPx = spacing,
            ),
        )
    }

    @Test
    fun publishGridRowCountAndRemainingMediaCount() {
        assertEquals(1, publishGridRowCount(itemCount = 1, maxCount = 9))
        assertEquals(1, publishGridRowCount(itemCount = 2, maxCount = 9))
        assertEquals(2, publishGridRowCount(itemCount = 3, maxCount = 9))
        assertEquals(3, publishGridRowCount(itemCount = 8, maxCount = 9))
        assertEquals(3, publishGridRowCount(itemCount = 9, maxCount = 9))
        assertEquals(1, publishGridRowCount(itemCount = 1, maxCount = 1))

        assertEquals(9, remainingPublishMediaCount(maxCount = 9, currentCount = 0))
        assertEquals(3, remainingPublishMediaCount(maxCount = 9, currentCount = 6))
        assertEquals(0, remainingPublishMediaCount(maxCount = 9, currentCount = 9))
        assertEquals(0, remainingPublishMediaCount(maxCount = 1, currentCount = 3))
    }
}
