package io.github.yaoiwi.anxinlauncher

/**
 * v0.15.39：子女设置页底部导航栏（Miuix NavigationBar）的纯逻辑。
 *
 * 把原来平铺的一条长页面（13 个分组）按 5 个底部 Tab 分发：
 *  0 常用（常用设置、桌面） 1 界面（桌面磁贴、长辈界面）
 *  2 提醒（家人、紧急信息卡、吃药提醒、长辈辅助）
 *  3 通话（通话与微信、远程看护） 4 更多（PIN、备份与恢复、关于）
 *
 * 搜索激活时跨全部 Tab 过滤（不受当前 Tab 限制），底部栏隐藏；清空搜索回到当前 Tab。
 * 分组归属不改变内部枚举或任何设置值，也不影响备份。
 */
object ElderSettingsTabs {
    const val COMMON = 0
    const val LOOK = 1
    const val REMIND = 2
    const val CALL = 3
    const val MORE = 4
    const val COUNT = 5

    data class Spec(val index: Int, val label: String)

    val ALL: List<Spec> = listOf(
        Spec(COMMON, "常用"),
        Spec(LOOK, "界面"),
        Spec(REMIND, "提醒"),
        Spec(CALL, "通话"),
        Spec(MORE, "更多"),
    )

    fun clamp(tab: Int): Int = tab.coerceIn(0, COUNT - 1)

    fun label(tab: Int): String = ALL[clamp(tab)].label

    private val GROUPS_BY_TAB: Map<Int, List<String>> = mapOf(
        COMMON to listOf(
            ElderSettingsKeywords.TITLE_COMMON,
            ElderSettingsKeywords.TITLE_DESKTOP,
        ),
        LOOK to listOf(
            ElderSettingsKeywords.TITLE_TILES,
            ElderSettingsKeywords.TITLE_LOOK,
        ),
        REMIND to listOf(
            ElderSettingsKeywords.TITLE_FAMILY,
            ElderSettingsKeywords.TITLE_INFO,
            ElderSettingsKeywords.TITLE_MEDS,
            ElderSettingsKeywords.TITLE_AUX,
        ),
        CALL to listOf(
            ElderSettingsKeywords.TITLE_CALL,
            ElderSettingsKeywords.TITLE_REMOTE,
        ),
        MORE to listOf(
            ElderSettingsKeywords.TITLE_PIN,
            ElderSettingsKeywords.TITLE_BACKUP,
            ElderSettingsKeywords.TITLE_ABOUT,
        ),
    )

    fun groupsForTab(tab: Int): List<String> = GROUPS_BY_TAB[clamp(tab)].orEmpty()

    /** 非搜索时只显示当前 Tab 下的分组；搜索时返回 true（由各组原有 sXxx 条件决定具体显隐） */
    fun showGroup(tab: Int, groupTitle: String, searchActive: Boolean): Boolean {
        if (searchActive) return true
        return groupTitle in groupsForTab(tab)
    }

    /** 搜索时隐藏底部导航栏（键盘弹起时让搜索结果占满高度），清空搜索恢复 */
    fun showBottomBar(searchActive: Boolean): Boolean = !searchActive

    /** v0.15.40：悬浮液态玻璃底栏高度 + 外边距预留，让列表最后一项也能滚到玻璃上方 */
    const val BOTTOM_CLEARANCE_DP: Float = 112f
    const val SEARCH_BOTTOM_SPACER_DP: Float = 12f

    fun bottomSpacerDp(searchActive: Boolean): Float =
        if (searchActive) SEARCH_BOTTOM_SPACER_DP else BOTTOM_CLEARANCE_DP

    /** 「常用」Tab 右上角的权限未开全小红点 */
    fun showBadge(tab: Int, permissionsMissing: Boolean): Boolean =
        clamp(tab) == COMMON && permissionsMissing
}
