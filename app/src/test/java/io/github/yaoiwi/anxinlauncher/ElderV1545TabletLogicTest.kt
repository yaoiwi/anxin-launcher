package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.15.45：平板 / 大屏动态加列与表单限宽的纯逻辑 */
class ElderV1545TabletLogicTest {

    @Test
    fun phoneWidths_keepAllThreeThemesExactlyAsBefore() {
        for (w in listOf(320f, 360f, 390f, 412f)) {
            assertEquals(4, ElderTabletLayout.startColumns(w))
            assertEquals(2, ElderTabletLayout.bigIconColumns(w))
            assertEquals(2, ElderTabletLayout.classicColumns(w))
            assertEquals(w, ElderTabletLayout.settingsContentWidthDp(w), 0.01f)
            assertEquals(w, ElderTabletLayout.settingsBarWidthDp(w), 0.01f)
        }
    }

    @Test
    fun startColumns_growsInEvenStepsForTablets() {
        assertEquals(4, ElderTabletLayout.startColumns(360f))
        assertEquals(6, ElderTabletLayout.startColumns(576f))
        assertEquals(6, ElderTabletLayout.startColumns(600f))
        assertEquals(8, ElderTabletLayout.startColumns(800f))
        assertEquals(8, ElderTabletLayout.startColumns(1280f))
        assertEquals(4, ElderTabletLayout.startColumns(0f))
        // 平板每格基准宽不低于适老下限
        for (w in listOf(576f, 800f, 1280f)) {
            val cols = ElderTabletLayout.startColumns(w)
            assertTrue(ElderStartScreenLogic.cellWidthDp(w, columns = cols) >= ElderTabletLayout.MIN_START_CELL_DP)
        }
    }

    @Test
    fun bigIconColumns_doublesOnTabletsWithSquareTilesKeptLarge() {
        assertEquals(2, ElderTabletLayout.bigIconColumns(360f))
        assertEquals(4, ElderTabletLayout.bigIconColumns(576f))
        assertEquals(4, ElderTabletLayout.bigIconColumns(1280f))
        for (w in listOf(576f, 800f, 1280f)) {
            val cols = ElderTabletLayout.bigIconColumns(w)
            assertTrue(ElderBigTileLogic.tileWidthDp(w, columns = cols) >= ElderTabletLayout.MIN_BIG_ICON_TILE_DP)
            assertEquals((8 + cols - 1) / cols, ElderBigTileLogic.rows(8, columns = cols))
        }
    }

    @Test
    fun classicColumns_scalesFromTwoToFour() {
        assertEquals(2, ElderTabletLayout.classicColumns(360f))
        assertEquals(3, ElderTabletLayout.classicColumns(576f))
        assertEquals(3, ElderTabletLayout.classicColumns(600f))
        assertEquals(4, ElderTabletLayout.classicColumns(800f))
        assertEquals(4, ElderTabletLayout.classicColumns(1280f))
    }

    @Test
    fun settingsAndDialogs_areCappedOnTablets() {
        assertEquals(760f, ElderTabletLayout.settingsContentWidthDp(1280f), 0.01f)
        assertEquals(620f, ElderTabletLayout.settingsBarWidthDp(1280f), 0.01f)
        // 平板底栏 5 格等分后每格仍 ≥100dp
        val slot = (ElderTabletLayout.settingsBarWidthDp(1280f) -
            ElderSettingsTabs.BAR_OUTER_MARGIN_DP * 2 -
            ElderSettingsTabs.BAR_HORIZONTAL_PADDING_DP * 2) / ElderSettingsTabs.COUNT
        assertTrue(slot >= 100f)
        // 手机弹窗高度保持原值不变；平板横屏按屏高收敛
        assertEquals(700f, ElderTabletLayout.dialogMaxHeightDp(700f, 360, 800), 0.01f)
        assertEquals(590.4f, ElderTabletLayout.dialogMaxHeightDp(700f, 1280, 720), 0.01f)
        assertTrue(ElderTabletLayout.dialogMaxHeightDp(660f, 1280, 600) >= ElderTabletLayout.DIALOG_MIN_MAX_HEIGHT_DP)
    }

    @Test
    fun startLayoutBoxes_onEightColumnsStayInsideContainerWithoutOverlap() {
        val keys = (0 until 10).map { "key_$it" }
        val containerW = 1200f
        val cols = ElderTabletLayout.startColumns(containerW)
        assertEquals(8, cols)
        val (boxes, totalH) = ElderStartScreenLogic.layoutBoxes(
            keys = keys,
            sizeMode = ElderStartScreenLogic.SIZE_UNIFORM,
            containerWidthDp = containerW,
            columns = cols,
        )
        assertEquals(10, boxes.size)
        assertTrue(totalH > 0f)
        boxes.forEach { b ->
            assertTrue(b.xDp >= 0f)
            assertTrue(b.xDp + b.widthDp <= containerW + 0.01f)
            assertTrue(b.widthDp >= ElderTabletLayout.MIN_START_CELL_DP * 2)
        }
        for (i in boxes.indices) for (j in i + 1 until boxes.size) {
            val a = boxes[i]; val b = boxes[j]
            val overlap = a.xDp < b.xDp + b.widthDp && a.xDp + a.widthDp > b.xDp &&
                a.yDp < b.yDp + b.heightDp && a.yDp + a.heightDp > b.yDp
            assertFalse("tiles $i and $j overlap", overlap)
        }
    }

    @Test
    fun startLayoutBoxes_defaultColumnsRemainBackwardCompatible() {
        val keys = listOf("a", "b", "c", "d")
        val old = ElderStartScreenLogic.layoutBoxes(keys, ElderStartScreenLogic.SIZE_UNIFORM, containerWidthDp = 336f)
        val same = ElderStartScreenLogic.layoutBoxes(
            keys, ElderStartScreenLogic.SIZE_UNIFORM, containerWidthDp = 336f,
            columns = ElderStartScreenLogic.GRID_COLUMNS,
        )
        assertEquals(old, same)
    }
}
