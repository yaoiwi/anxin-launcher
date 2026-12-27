package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.15.39：子女设置底部导航栏分组归属与搜索/小红点逻辑 */
class ElderV1539LogicTest {

    @Test
    fun tabSpecs_areFiveStableAndClamped() {
        assertEquals(5, ElderSettingsTabs.COUNT)
        assertEquals(listOf("常用", "界面", "提醒", "联系", "更多"), ElderSettingsTabs.ALL.map { it.label })
        assertEquals(0, ElderSettingsTabs.clamp(-3))
        assertEquals(4, ElderSettingsTabs.clamp(99))
        assertEquals("常用", ElderSettingsTabs.label(0))
        assertEquals("更多", ElderSettingsTabs.label(4))
        assertEquals("更多", ElderSettingsTabs.label(100))
    }

    @Test
    fun groups_coverAll13KeywordsExactlyOnceWithoutOverlap() {
        val expected = listOf(
            ElderSettingsKeywords.TITLE_COMMON,
            ElderSettingsKeywords.TITLE_DESKTOP,
            ElderSettingsKeywords.TITLE_TILES,
            ElderSettingsKeywords.TITLE_FAMILY,
            ElderSettingsKeywords.TITLE_INFO,
            ElderSettingsKeywords.TITLE_MEDS,
            ElderSettingsKeywords.TITLE_AUX,
            ElderSettingsKeywords.TITLE_CALL,
            ElderSettingsKeywords.TITLE_REMOTE,
            ElderSettingsKeywords.TITLE_LOOK,
            ElderSettingsKeywords.TITLE_PIN,
            ElderSettingsKeywords.TITLE_BACKUP,
            ElderSettingsKeywords.TITLE_ABOUT,
        )
        val grouped = ElderSettingsTabs.ALL.flatMap { ElderSettingsTabs.groupsForTab(it.index) }
        assertEquals(13, grouped.size)
        assertEquals(13, grouped.toSet().size)
        assertEquals(expected.toSet(), grouped.toSet())
    }

    @Test
    fun showGroup_filtersByTabWhenIdle_andShowsAllWhenSearching() {
        assertTrue(ElderSettingsTabs.showGroup(ElderSettingsTabs.COMMON, ElderSettingsKeywords.TITLE_COMMON, false))
        assertTrue(ElderSettingsTabs.showGroup(ElderSettingsTabs.COMMON, ElderSettingsKeywords.TITLE_DESKTOP, false))
        assertFalse(ElderSettingsTabs.showGroup(ElderSettingsTabs.COMMON, ElderSettingsKeywords.TITLE_BACKUP, false))
        assertTrue(ElderSettingsTabs.showGroup(ElderSettingsTabs.CALL, ElderSettingsKeywords.TITLE_CALL, false))
        assertFalse(ElderSettingsTabs.showGroup(ElderSettingsTabs.CALL, ElderSettingsKeywords.TITLE_AUX, false))
        // v0.15.44：家人挪到「联系」Tab 第一位，不再出现在「提醒」
        assertFalse(ElderSettingsTabs.showGroup(ElderSettingsTabs.REMIND, ElderSettingsKeywords.TITLE_FAMILY, false))
        assertEquals(
            listOf(
                ElderSettingsKeywords.TITLE_FAMILY,
                ElderSettingsKeywords.TITLE_CALL,
                ElderSettingsKeywords.TITLE_REMOTE,
            ),
            ElderSettingsTabs.groupsForTab(ElderSettingsTabs.CALL),
        )
        assertEquals(
            listOf(
                ElderSettingsKeywords.TITLE_INFO,
                ElderSettingsKeywords.TITLE_MEDS,
                ElderSettingsKeywords.TITLE_AUX,
            ),
            ElderSettingsTabs.groupsForTab(ElderSettingsTabs.REMIND),
        )
        // 搜索时任何 Tab 下都允许显示分组（具体由原有 sXxx 条件过滤）
        assertTrue(ElderSettingsTabs.showGroup(ElderSettingsTabs.MORE, ElderSettingsKeywords.TITLE_AUX, true))
        assertTrue(ElderSettingsTabs.showGroup(999, ElderSettingsKeywords.TITLE_COMMON, true))
    }

    @Test
    fun bottomBarAndBadge_rules() {
        assertTrue(ElderSettingsTabs.showBottomBar(false))
        assertFalse(ElderSettingsTabs.showBottomBar(true))
        assertTrue(ElderSettingsTabs.showBadge(ElderSettingsTabs.COMMON, permissionsMissing = true))
        assertFalse(ElderSettingsTabs.showBadge(ElderSettingsTabs.COMMON, permissionsMissing = false))
        assertFalse(ElderSettingsTabs.showBadge(ElderSettingsTabs.CALL, permissionsMissing = true))
    }

    @Test
    fun bottomSpacer_leavesRoomForFloatingGlassBar_onlyWhenVisible() {
        assertTrue(ElderSettingsTabs.bottomSpacerDp(false) >= 100f)
        assertTrue(
            ElderSettingsTabs.bottomSpacerDp(false) >=
                ElderSettingsTabs.BAR_HEIGHT_DP + ElderSettingsTabs.BAR_BOTTOM_MARGIN_DP + 48f,
        )
        assertEquals(ElderSettingsTabs.BOTTOM_CLEARANCE_DP, ElderSettingsTabs.bottomSpacerDp(false))
        assertTrue(ElderSettingsTabs.bottomSpacerDp(true) < 24f)
        assertEquals(ElderSettingsTabs.SEARCH_BOTTOM_SPACER_DP, ElderSettingsTabs.bottomSpacerDp(true))
    }

    @Test
    fun glassBarSpacing_fillsWidthWithWideTouchSlots() {
        // 360dp 常见屏宽：胶囊宽 336dp，内边距各 6dp 后每格 64.8dp（旧版仅 52dp）
        assertEquals(336f, ElderSettingsTabs.barWidthDp(360f), 0.01f)
        assertEquals(64.8f, ElderSettingsTabs.tabSlotWidthDp(336f), 0.01f)
        // 320dp 窄屏也保持每格至少 56dp、且远高于 48dp 最低触控标准
        assertTrue(ElderSettingsTabs.tabSlotWidthDp(ElderSettingsTabs.barWidthDp(320f)) >= 56f)
        // 极端宽度防御不为负，触控目标不低于 48dp（常规手机屏宽均满足）
        assertEquals(0f, ElderSettingsTabs.barWidthDp(10f), 0.01f)
        assertEquals(0f, ElderSettingsTabs.tabSlotWidthDp(0f), 0.01f)
        assertTrue(ElderSettingsTabs.TAB_ROW_HEIGHT_DP >= 48f)
        assertTrue(ElderSettingsTabs.BAR_HEIGHT_DP > ElderSettingsTabs.TAB_ROW_HEIGHT_DP)
    }

    @Test
    fun searchIntegration_matchesGroupTitlesInsideTabs() {
        // 在「更多」Tab 里搜索其它 Tab 的关键词，仍能命中对应分组（跨 Tab 搜索）
        val s = ElderSettingsSearch("夜间勿扰")
        assertTrue(s.active)
        assertTrue(s.sectionVisible(ElderSettingsKeywords.TITLE_AUX, ElderSettingsKeywords.AUX_ROWS))
        assertTrue(ElderSettingsTabs.showGroup(ElderSettingsTabs.MORE, ElderSettingsKeywords.TITLE_AUX, s.active))
        assertTrue(ElderSettingsTabs.showBottomBar(s.active).not())
    }
}
