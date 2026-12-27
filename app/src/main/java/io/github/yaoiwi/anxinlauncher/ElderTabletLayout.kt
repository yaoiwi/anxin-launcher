package io.github.yaoiwi.anxinlauncher

/**
 * v0.15.45：平板 / 大屏适配的纯逻辑与尺寸参数。
 *
 * 设计原则：
 * - 手机（常见 320–412dp 宽）所有列数与宽度保持原样，不因本次改动改变任何既有布局；
 * - 平板 / 折叠屏展开按「最小单元格宽度」反算列数，动态加列铺满大屏，同时保证
 *   每个磁贴、卡片都不小于适老尺寸下限（不会因为列数过多而变小）；
 * - 表单式的子女设置页与弹窗不做横向拉伸，限制最大宽度并居中，避免一行文字与开关相距过远；
 * - 与 ElderGuard.shouldLockPortrait(smallestScreenWidthDp < 600) 的平板判定保持一致。
 */
object ElderTabletLayout {
    /** 与 ElderGuard.shouldLockPortrait 一致的小屏边界（sw < 600dp 锁竖屏） */
    const val TABLET_BREAKPOINT_DP = 600

    // —— 桌面三套主题：最小单元格宽度与列数上下限 ——
    /** Windows 磁贴基准格最小宽（手机 360dp 下约 84dp，加列后仍 ≥76dp） */
    const val MIN_START_CELL_DP = 76f
    const val MIN_START_COLUMNS = ElderStartScreenLogic.GRID_COLUMNS
    const val MAX_START_COLUMNS = 8

    /** 客厅大屏正方形最小边长（412dp 大屏手机仍 2 列，576dp 平板升 4 列，单格 ≥132dp） */
    const val MIN_BIG_ICON_TILE_DP = 132f
    const val MIN_BIG_ICON_COLUMNS = ElderBigTileLogic.GRID_COLUMNS
    const val MAX_BIG_ICON_COLUMNS = 4

    /** 简约卡片最小卡片宽度（手机 360dp 下约 166dp，加列后仍 ≥150dp） */
    const val MIN_CLASSIC_CARD_DP = 150f
    const val MIN_CLASSIC_COLUMNS = 2
    const val MAX_CLASSIC_COLUMNS = 4

    // —— 表单 / 弹窗最大宽度：大屏上居中限宽，不横向拉长 ——
    const val SETTINGS_CONTENT_MAX_WIDTH_DP = 760f
    const val SETTINGS_BAR_MAX_WIDTH_DP = 620f
    const val DIALOG_MAX_WIDTH_DP = 640f

    /** 平板横屏弹窗高度不超过屏高的比例，避免 660–700dp 的固定上限在横屏溢出 */
    const val DIALOG_HEIGHT_SCREEN_RATIO = 0.82f
    const val DIALOG_MIN_MAX_HEIGHT_DP = 360f

    /**
     * 按容器宽度反算列数；手机恒返回 baseColumns，平板按最小单元格宽度向下取整。
     * @param requireEven 为 true 时取不超过计算值的最大偶数（Windows 2×2/2×1 拼图需要偶数列铺满）
     */
    fun columnsForWidth(
        containerWidthDp: Float,
        gapDp: Float,
        minCellDp: Float,
        baseColumns: Int,
        maxColumns: Int,
        requireEven: Boolean = false,
    ): Int {
        val base = baseColumns.coerceAtLeast(1)
        val cap = maxColumns.coerceAtLeast(base)
        if (!containerWidthDp.isFinite() || containerWidthDp <= 0f) return base
        val fit = ((containerWidthDp + gapDp) / (minCellDp + gapDp)).toInt().coerceAtLeast(base)
        val clamped = fit.coerceAtMost(cap)
        return if (requireEven && clamped % 2 != 0) (clamped - 1).coerceAtLeast(base) else clamped
    }

    /** Windows 磁贴列数：手机 4 列，600dp 平板 6 列，≥800dp 平板 8 列 */
    fun startColumns(containerWidthDp: Float): Int = columnsForWidth(
        containerWidthDp = containerWidthDp,
        gapDp = ElderStartScreenLogic.GAP_DP,
        minCellDp = MIN_START_CELL_DP,
        baseColumns = MIN_START_COLUMNS,
        maxColumns = MAX_START_COLUMNS,
        requireEven = true,
    )

    /** 客厅大屏列数：手机 2 列，≥600dp 平板 4 列 */
    fun bigIconColumns(containerWidthDp: Float): Int = columnsForWidth(
        containerWidthDp = containerWidthDp,
        gapDp = ElderBigTileLogic.GRID_GAP_DP,
        minCellDp = MIN_BIG_ICON_TILE_DP,
        baseColumns = MIN_BIG_ICON_COLUMNS,
        maxColumns = MAX_BIG_ICON_COLUMNS,
    )

    /** 简约卡片列数：手机 2 列，600dp 平板 3 列，≥750dp 平板 4 列 */
    fun classicColumns(containerWidthDp: Float): Int = columnsForWidth(
        containerWidthDp = containerWidthDp,
        gapDp = 14f,
        minCellDp = MIN_CLASSIC_CARD_DP,
        baseColumns = MIN_CLASSIC_COLUMNS,
        maxColumns = MAX_CLASSIC_COLUMNS,
    )

    /** 设置页内容最大宽度：手机不限（返回屏宽本身），平板居中限宽 */
    fun settingsContentWidthDp(screenWidthDp: Float): Float =
        if (screenWidthDp < TABLET_BREAKPOINT_DP) screenWidthDp
        else SETTINGS_CONTENT_MAX_WIDTH_DP.coerceAtMost(screenWidthDp)

    /** 设置页底部导航栏最大宽度：手机保持撑满，平板限宽居中，每格仍 ≥100dp */
    fun settingsBarWidthDp(screenWidthDp: Float): Float =
        if (screenWidthDp < TABLET_BREAKPOINT_DP) screenWidthDp
        else SETTINGS_BAR_MAX_WIDTH_DP.coerceAtMost(screenWidthDp)

    /** 弹窗高度上限：手机完全沿用原设定的 phoneMaxDp，平板横屏按屏高收一收 */
    fun dialogMaxHeightDp(phoneMaxDp: Float, screenWidthDp: Int, screenHeightDp: Int): Float {
        if (screenWidthDp < TABLET_BREAKPOINT_DP || screenHeightDp <= 0) return phoneMaxDp
        val byScreen = screenHeightDp * DIALOG_HEIGHT_SCREEN_RATIO
        return phoneMaxDp.coerceAtMost(maxOf(byScreen, DIALOG_MIN_MAX_HEIGHT_DP))
    }

}
