package io.github.yaoiwi.anxinlauncher

/**
 * v0.15.36：「客厅大屏」主题（原名「大图标」，客厅大屏风格 2 列大块圆角磁贴）的纯逻辑。
 *
 * - 内置动作映射到 Phosphor Icons Fill（MIT License, https://phosphoricons.com）白色实心图形；
 * - 第三方应用不映射图形，界面直接读取已安装 App 的官方图标；
 * - 每类动作固定一组渐变底（起始亮 → 结束深），用户手动配色（ElderTilePalette 序号）优先；
 * - 网格固定 2 列、每块为正方形，标签常驻块下方。
 */
object ElderBigTileLogic {
    const val GRID_COLUMNS = 2
    const val GRID_GAP_DP = 12f
    const val ROW_GAP_DP = 16f
    const val LABEL_TOP_GAP_DP = 7f
    const val TILE_CORNER_DP = 28f
    const val GLYPH_VIEWBOX = 256f

    /** 渐变底：ARGB 颜色对（start = 左上较亮，end = 右下较深） */
    data class Gradient(val startArgb: Long, val endArgb: Long)

    /** 与 ElderTilePalette 顺序一致的底色，仅用于从自定义色板派生渐变 */
    private val PALETTE_BASE_ARGB: List<Long> = listOf(
        0xFF0074D2L, 0xFF107C10L, 0xFFD83B01L, 0xFFFFB900L,
        0xFF5C2D91L, 0xFF007E73L, 0xFFB4009EL, 0xFF596870L,
    )

    // —— Phosphor Icons Fill path data（viewBox 0 0 256 256，MIT） ——
    private const val PATH_PHONE_CALL = "M144.27 45.93a8 8 0 0 1 9.8-5.66a86.22 86.22 0 0 1 61.66 61.66a8 8 0 0 1-5.66 9.8a8.2 8.2 0 0 1-2.07.27a8 8 0 0 1-7.73-5.93a70.35 70.35 0 0 0-50.33-50.34a8 8 0 0 1-5.67-9.8m-2.33 41.8c13.79 3.68 22.65 12.55 26.33 26.34A8 8 0 0 0 176 120a8.2 8.2 0 0 0 2.07-.27a8 8 0 0 0 5.66-9.8c-5.12-19.16-18.5-32.54-37.66-37.66a8 8 0 1 0-4.13 15.46m72.43 78.73l-47.11-21.11l-.13-.06a16 16 0 0 0-15.17 1.4a8 8 0 0 0-.75.56L126.87 168c-15.42-7.49-31.34-23.29-38.83-38.51l20.78-24.71c.2-.25.39-.5.57-.77a16 16 0 0 0 1.32-15.06v-.12L89.54 41.64a16 16 0 0 0-16.62-9.52A56.26 56.26 0 0 0 24 88c0 79.4 64.6 144 144 144a56.26 56.26 0 0 0 55.88-48.92a16 16 0 0 0-9.51-16.62"
    private const val PATH_PHONE = "M231.88 175.08A56.26 56.26 0 0 1 176 224C96.6 224 32 159.4 32 80a56.26 56.26 0 0 1 48.92-55.88a16 16 0 0 1 16.62 9.52l21.12 47.15v.12A16 16 0 0 1 117.39 96c-.18.27-.37.52-.57.77L96 121.45c7.49 15.22 23.41 31 38.83 38.51l24.34-20.71a8 8 0 0 1 .75-.56a16 16 0 0 1 15.17-1.4l.13.06l47.11 21.11a16 16 0 0 1 9.55 16.62"
    private const val PATH_PHONE_X = "M146.34 98.34L164.69 80l-18.35-18.34a8 8 0 0 1 11.32-11.32L176 68.69l18.34-18.35a8 8 0 0 1 11.32 11.32L187.32 80l18.34 18.34a8 8 0 0 1-11.32 11.32L176 91.31l-18.34 18.35a8 8 0 0 1-11.32-11.32m68 68.12l-47.11-21.11l-.13-.06a16 16 0 0 0-15.17 1.4a8 8 0 0 0-.75.56L126.87 168c-15.42-7.49-31.34-23.29-38.83-38.51l20.78-24.71c.2-.25.39-.5.57-.77a16 16 0 0 0 1.32-15.06v-.12L89.54 41.64a16 16 0 0 0-16.62-9.52A56.26 56.26 0 0 0 24 88c0 79.4 64.6 144 144 144a56.26 56.26 0 0 0 55.88-48.92a16 16 0 0 0-9.51-16.62Z"
    private const val PATH_CHAT_DOTS = "M128 24a104 104 0 0 0-91.82 152.88l-11.35 34.05a16 16 0 0 0 20.24 20.24l34.05-11.35A104 104 0 1 0 128 24M84 140a12 12 0 1 1 12-12a12 12 0 0 1-12 12m44 0a12 12 0 1 1 12-12a12 12 0 0 1-12 12m44 0a12 12 0 1 1 12-12a12 12 0 0 1-12 12"
    private const val PATH_USERS_THREE = "M64.12 147.8a4 4 0 0 1-4 4.2H16a8 8 0 0 1-7.8-6.17a8.35 8.35 0 0 1 1.62-6.93A67.8 67.8 0 0 1 37 117.51a40 40 0 1 1 66.46-35.8a3.94 3.94 0 0 1-2.27 4.18A64.08 64.08 0 0 0 64 144c0 1.28 0 2.54.12 3.8m182-8.91A67.76 67.76 0 0 0 219 117.51a40 40 0 1 0-66.46-35.8a3.94 3.94 0 0 0 2.27 4.18A64.08 64.08 0 0 1 192 144c0 1.28 0 2.54-.12 3.8a4 4 0 0 0 4 4.2H240a8 8 0 0 0 7.8-6.17a8.33 8.33 0 0 0-1.63-6.94Zm-89 43.18a48 48 0 1 0-58.37 0A72.13 72.13 0 0 0 65.07 212A8 8 0 0 0 72 224h112a8 8 0 0 0 6.93-12a72.15 72.15 0 0 0-33.74-29.93Z"
    private const val PATH_QR_CODE = "M120 56v48a16 16 0 0 1-16 16H56a16 16 0 0 1-16-16V56a16 16 0 0 1 16-16h48a16 16 0 0 1 16 16m-16 80H56a16 16 0 0 0-16 16v48a16 16 0 0 0 16 16h48a16 16 0 0 0 16-16v-48a16 16 0 0 0-16-16m96-96h-48a16 16 0 0 0-16 16v48a16 16 0 0 0 16 16h48a16 16 0 0 0 16-16V56a16 16 0 0 0-16-16m-56 144a8 8 0 0 0 8-8v-32a8 8 0 0 0-16 0v32a8 8 0 0 0 8 8m64-32h-24v-8a8 8 0 0 0-16 0v56h-24a8 8 0 0 0 0 16h32a8 8 0 0 0 8-8v-40h24a8 8 0 0 0 0-16m0 32a8 8 0 0 0-8 8v16a8 8 0 0 0 16 0v-16a8 8 0 0 0-8-8"
    private const val PATH_SCAN = "M224 40v40a8 8 0 0 1-16 0V48h-32a8 8 0 0 1 0-16h40a8 8 0 0 1 8 8M80 208H48v-32a8 8 0 0 0-16 0v40a8 8 0 0 0 8 8h40a8 8 0 0 0 0-16m136-40a8 8 0 0 0-8 8v32h-32a8 8 0 0 0 0 16h40a8 8 0 0 0 8-8v-40a8 8 0 0 0-8-8M40 88a8 8 0 0 0 8-8V48h32a8 8 0 0 0 0-16H40a8 8 0 0 0-8 8v40a8 8 0 0 0 8 8m32-8v96a8 8 0 0 0 8 8h96a8 8 0 0 0 8-8V80a8 8 0 0 0-8-8H80a8 8 0 0 0-8 8"
    private const val PATH_HAND_COINS = "M128.09 57.38a36 36 0 0 1 55.17-27.82a4 4 0 0 1-.56 7A52.06 52.06 0 0 0 152 84c0 1.17 0 2.34.12 3.49a4 4 0 0 1-6 3.76a36 36 0 0 1-18.03-33.87M240 160.61a24.47 24.47 0 0 1-13.6 22l-.44.2l-38.83 16.54a7 7 0 0 1-1.19.4l-64 16a8 8 0 0 1-1.94.25H16a16 16 0 0 1-16-16v-40a16 16 0 0 1 16-16h28.69l22.62-22.63A31.82 31.82 0 0 1 89.94 112H140a28 28 0 0 1 27.25 34.45l41.84-9.62A24.61 24.61 0 0 1 240 160.61m-16 0a8.61 8.61 0 0 0-10.87-8.3l-.31.08l-67 15.41a8.3 8.3 0 0 1-1.79.2H112a8 8 0 0 1 0-16h28a12 12 0 0 0 0-24H89.94a15.86 15.86 0 0 0-11.31 4.69L56 155.31V200h63l62.43-15.61l38-16.18a8.56 8.56 0 0 0 4.57-7.6M168 84a36 36 0 1 0 36-36a36 36 0 0 0-36 36"
    private const val PATH_MONEY_WAVY = "M244.24 60a8 8 0 0 0-7.75-.4c-42.93 21-73.59 11.16-106 .78c-34.09-10.85-69.29-22.1-118 1.68A8 8 0 0 0 8 69.24v119.93a8 8 0 0 0 11.51 7.19c42.93-21 73.59-11.16 106.05-.78c19.24 6.15 38.84 12.42 61 12.42c17.09 0 35.73-3.72 56.91-14.06a8 8 0 0 0 4.49-7.18V66.83a8 8 0 0 0-3.72-6.83M48 152a8 8 0 0 1-16 0V88a8 8 0 0 1 16 0Zm80 8a32 32 0 1 1 32-32a32 32 0 0 1-32 32m96 8a8 8 0 0 1-16 0v-64a8 8 0 0 1 16 0Z"
    private const val PATH_BARCODE = "M224 40H32a8 8 0 0 0-8 8v160a8 8 0 0 0 8 8h192a8 8 0 0 0 8-8V48a8 8 0 0 0-8-8M40 64a8 8 0 0 1 8-8h32a8 8 0 0 1 0 16H56v24a8 8 0 0 1-16 0Zm40 136H48a8 8 0 0 1-8-8v-32a8 8 0 0 1 16 0v24h24a8 8 0 0 1 0 16m24-48a8 8 0 0 1-16 0v-48a8 8 0 0 1 16 0Zm32 0a8 8 0 0 1-16 0v-48a8 8 0 0 1 16 0Zm24 8a8 8 0 0 1-8-8v-48a8 8 0 0 1 16 0v48a8 8 0 0 1-8 8m56 32a8 8 0 0 1-8 8h-32a8 8 0 0 1 0-16h24v-24a8 8 0 0 1 16 0Zm0-96a8 8 0 0 1-16 0V72h-24a8 8 0 0 1 0-16h32a8 8 0 0 1 8 8Z"
    private const val PATH_CAMERA = "M208 56h-27.72l-13.63-20.44A8 8 0 0 0 160 32H96a8 8 0 0 0-6.65 3.56L75.71 56H48a24 24 0 0 0-24 24v112a24 24 0 0 0 24 24h160a24 24 0 0 0 24-24V80a24 24 0 0 0-24-24m-44 76a36 36 0 1 1-36-36a36 36 0 0 1 36 36"
    private const val PATH_ADDRESS_BOOK = "M160 112a24 24 0 1 1-24-24a24 24 0 0 1 24 24m64-72v176a16 16 0 0 1-16 16H64a16 16 0 0 1-16-16v-24H32a8 8 0 0 1 0-16h16v-40H32a8 8 0 0 1 0-16h16V80H32a8 8 0 0 1 0-16h16V40a16 16 0 0 1 16-16h144a16 16 0 0 1 16 16m-33.6 123.2a67.9 67.9 0 0 0-27.4-21.69a40 40 0 1 0-53.94 0A67.9 67.9 0 0 0 81.6 163.2a8 8 0 1 0 12.8 9.6a52 52 0 0 1 83.2 0a8 8 0 1 0 12.8-9.6"
    private const val PATH_ID_CARD = "M112 120a16 16 0 1 1-16-16a16 16 0 0 1 16 16m120-64v144a16 16 0 0 1-16 16H40a16 16 0 0 1-16-16V56a16 16 0 0 1 16-16h176a16 16 0 0 1 16 16m-96.25 110a39.76 39.76 0 0 0-17.19-23.34a32 32 0 1 0-45.12 0A39.84 39.84 0 0 0 56.25 166a8 8 0 0 0 15.5 4c2.64-10.25 13.06-18 24.25-18s21.62 7.73 24.25 18a8 8 0 1 0 15.5-4M200 144a8 8 0 0 0-8-8h-40a8 8 0 0 0 0 16h40a8 8 0 0 0 8-8m0-32a8 8 0 0 0-8-8h-40a8 8 0 0 0 0 16h40a8 8 0 0 0 8-8"
    private const val PATH_FLASHLIGHT = "M184 16H72a16 16 0 0 0-16 16v45.33a16.12 16.12 0 0 0 3.2 9.6L80 114.67V224a16 16 0 0 0 16 16h64a16 16 0 0 0 16-16V114.67l20.8-27.74a16.12 16.12 0 0 0 3.2-9.6V32a16 16 0 0 0-16-16m-48 136a8 8 0 0 1-16 0v-32a8 8 0 0 1 16 0ZM72 56V32h112v24Z"
    private const val PATH_MOON = "M235.54 150.21a104.84 104.84 0 0 1-37 52.91A104 104 0 0 1 32 120a103.1 103.1 0 0 1 20.88-62.52a104.84 104.84 0 0 1 52.91-37a8 8 0 0 1 10 10a88.08 88.08 0 0 0 109.8 109.8a8 8 0 0 1 10 10Z"
    private const val PATH_SUN = "M120 40V16a8 8 0 0 1 16 0v24a8 8 0 0 1-16 0m8 24a64 64 0 1 0 64 64a64.07 64.07 0 0 0-64-64m-69.66 5.66a8 8 0 0 0 11.32-11.32l-16-16a8 8 0 0 0-11.32 11.32Zm0 116.68l-16 16a8 8 0 0 0 11.32 11.32l16-16a8 8 0 0 0-11.32-11.32M192 72a8 8 0 0 0 5.66-2.34l16-16a8 8 0 0 0-11.32-11.32l-16 16A8 8 0 0 0 192 72m5.66 114.34a8 8 0 0 0-11.32 11.32l16 16a8 8 0 0 0 11.32-11.32ZM48 128a8 8 0 0 0-8-8H16a8 8 0 0 0 0 16h24a8 8 0 0 0 8-8m80 80a8 8 0 0 0-8 8v24a8 8 0 0 0 16 0v-24a8 8 0 0 0-8-8m112-88h-24a8 8 0 0 0 0 16h24a8 8 0 0 0 0-16"
    private const val PATH_GRID_NINE = "M84 52v40H28a4 4 0 0 1-4-4V64a16 16 0 0 1 16-16h40a4 4 0 0 1 4 4m16 152a4 4 0 0 0 4 4h48a4 4 0 0 0 4-4v-40h-56Zm-76-36v24a16 16 0 0 0 16 16h40a4 4 0 0 0 4-4v-40H28a4 4 0 0 0-4 4m0-56v32a4 4 0 0 0 4 4h56v-40H28a4 4 0 0 0-4 4m128-64h-48a4 4 0 0 0-4 4v40h56V52a4 4 0 0 0-4-4m76 60h-56v40h56a4 4 0 0 0 4-4v-32a4 4 0 0 0-4-4m-128 40h56v-40h-56ZM216 48h-40a4 4 0 0 0-4 4v40h56a4 4 0 0 0 4-4V64a16 16 0 0 0-16-16m12 116h-56v40a4 4 0 0 0 4 4h40a16 16 0 0 0 16-16v-24a4 4 0 0 0-4-4"
    private const val PATH_CALENDAR_CHECK = "M208 32h-24v-8a8 8 0 0 0-16 0v8H88v-8a8 8 0 0 0-16 0v8H48a16 16 0 0 0-16 16v160a16 16 0 0 0 16 16h160a16 16 0 0 0 16-16V48a16 16 0 0 0-16-16m-38.34 101.66l-48 48a8 8 0 0 1-11.32 0l-24-24a8 8 0 0 1 11.32-11.32L116 164.69l42.34-42.35a8 8 0 0 1 11.32 11.32M48 80V48h24v8a8 8 0 0 0 16 0v-8h80v8a8 8 0 0 0 16 0v-8h24v32Z"
    private const val PATH_VOLUME_UP = "M224 116v24a8 8 0 0 1-8 8h-28.72a68 68 0 0 1-78.56 78.72V238a8 8 0 0 1-16 0v-11.28A68 68 0 0 1 52.16 148H24a8 8 0 0 1-8-8v-24a8 8 0 0 1 8-8h28.72A68 68 0 0 1 131.28 29.28V18a8 8 0 0 1 16 0v11.28A68 68 0 0 1 187.28 108H216a8 8 0 0 1 8 8m-137.09 36h56.18a52 52 0 1 0-56.18 0m64.09-36.72A52 52 0 0 0 107.44 31.28a52.06 52.06 0 0 0-9.53 84M107.44 240a52 52 0 0 0 47.56-76.72a52.06 52.06 0 0 1-47.56 76.72M172 112h40v-24h16v24h40v16h-40v24h-16v-24h-40z"
    /** v1.4.2：媒体音量——喇叭加声波（fill 多子路径） */
    private const val PATH_MEDIA_VOLUME = "M48 88h40l62-46.5a8 8 0 0 1 12.8 6.4v160.2a8 8 0 0 1-12.8 6.4L88 168H48a8 8 0 0 1-8-8V96a8 8 0 0 1 8-8Zm140 -6a8 8 0 0 1 11.3-.3A65 65 0 0 1 220 128a65 65 0 0 1-20.7 46.3a8 8 0 0 1-11.3-11.3A49 49 0 0 0 204 128a49 49 0 0 0-15.7-34.7a8 8 0 0 1-.3-11.3Z"
    private const val PATH_CLOCK = "M128 24C70.56 24 24 70.56 24 128s46.56 104 104 104 104-46.56 104-104S185.44 24 128 24m0 184c-44.11 0-80-35.89-80-80s35.89-80 80-80 80 35.89 80 80-35.89 80-80 80m8-128h-16v48l40 24l8-13.86l-32-18.86Z"
    private const val PATH_APP_WINDOW = "M216 40H40a16 16 0 0 0-16 16v144a16 16 0 0 0 16 16h176a16 16 0 0 0 16-16V56a16 16 0 0 0-16-16M68 96a12 12 0 1 1 12-12a12 12 0 0 1-12 12m40 0a12 12 0 1 1 12-12a12 12 0 0 1-12 12"
    private const val PATH_VIDEO_CAMERA = "M192 72v112a16 16 0 0 1-16 16H32a16 16 0 0 1-16-16V72a16 16 0 0 1 16-16h144a16 16 0 0 1 16 16m58 .25a8.23 8.23 0 0 0-6.63 1.22l-33.59 22.39a4 4 0 0 0-1.78 3.33v57.62a4 4 0 0 0 1.78 3.33l33.78 22.52a8 8 0 0 0 8.58.19a8.33 8.33 0 0 0 3.86-7.17V80a8 8 0 0 0-6-7.75"

    /**
     * 内置动作 → 白色图形路径；第三方应用包名返回 null（界面改为显示已安装 App 的真实图标）。
     * 未知的 `@action/` 键回落到通用窗口图形，保证任何自定义动作都有图形可画。
     */
    fun glyphPath(key: String): String? = when {
        key == ElderGuard.ACTION_DIAL || ElderGuard.callPersonPhone(key) != null -> PATH_PHONE
        key == ElderGuard.ACTION_SMS -> PATH_CHAT_DOTS
        key == ElderGuard.ACTION_CAMERA -> PATH_CAMERA
        key == ElderGuard.ACTION_FAMILY -> PATH_USERS_THREE
        key == ElderGuard.ACTION_CONTACT_PICK -> PATH_ADDRESS_BOOK
        key == ElderGuard.ACTION_WX_CALL || ElderGuard.wxPersonTarget(key) != null -> PATH_PHONE_CALL
        key == ElderGuard.ACTION_WX_VIDEO -> PATH_VIDEO_CAMERA
        key == ElderGuard.ACTION_WX_VOICE -> PATH_CHAT_DOTS
        key == ElderGuard.ACTION_INFO -> PATH_ID_CARD
        key == ElderGuard.ACTION_TORCH -> PATH_FLASHLIGHT
        key == ElderGuard.ACTION_NIGHT -> PATH_MOON
        key == ElderGuard.ACTION_BRIGHTNESS -> PATH_SUN
        key == ElderGuard.ACTION_MISSED -> PATH_PHONE_X
        key == ElderGuard.ACTION_DIALPAD -> PATH_GRID_NINE
        key == ElderGuard.ACTION_WX_RECEIVE_QR -> PATH_HAND_COINS
        key == ElderGuard.ACTION_WX_SCAN -> PATH_QR_CODE
        key == ElderGuard.ACTION_WX_PAY -> PATH_BARCODE
        key == ElderGuard.ACTION_ALIPAY_RECEIVE_QR -> PATH_MONEY_WAVY
        key == ElderGuard.ACTION_ALIPAY_SCAN -> PATH_SCAN
        key == ElderGuard.ACTION_ALIPAY_PAY -> PATH_BARCODE
        key == ElderGuard.ACTION_TODAY -> PATH_CALENDAR_CHECK
        key == ElderGuard.ACTION_TIME_SPEECH -> PATH_CLOCK
        key == ElderGuard.ACTION_VOLUME_UP -> PATH_VOLUME_UP
        key == ElderGuard.ACTION_RING_UP -> PATH_PHONE_CALL
        key == ElderGuard.ACTION_MEDIA_UP -> PATH_MEDIA_VOLUME
        key == ElderGuard.ACTION_VOLUME_DOWN -> PATH_MEDIA_VOLUME
        key.startsWith("@") -> PATH_APP_WINDOW
        else -> null
    }

    /**
     * 磁贴渐变底：手动配色（0..7，对应 ElderTilePalette）优先并把纯色派生为「亮 → 深」渐变；
     * 否则按动作语义分配固定渐变；第三方应用用深色底，让真实应用图标自己出彩。
     */
    fun gradientFor(key: String, colorOverride: Int? = null): Gradient {
        if (colorOverride != null && colorOverride in PALETTE_BASE_ARGB.indices) {
            val base = PALETTE_BASE_ARGB[colorOverride]
            return Gradient(
                startArgb = blendArgb(base, 0xFFFFFFFFL, 0.16f),
                endArgb = blendArgb(base, 0xFF000000L, 0.22f),
            )
        }
        val wxPerson = ElderGuard.wxPersonTarget(key) != null
        val personPhone = ElderGuard.callPersonPhone(key) != null
        return when {
            key == ElderGuard.ACTION_WX_CALL || key == ElderGuard.ACTION_WX_VOICE ||
                key == ElderGuard.ACTION_WX_VIDEO || wxPerson ->
                Gradient(0xFF31D982L, 0xFF0A8A4EL)
            key == ElderGuard.ACTION_FAMILY -> Gradient(0xFFFF9166L, 0xFFD94A45L)
            key == ElderGuard.ACTION_DIAL || personPhone || key == ElderGuard.ACTION_CONTACT_PICK ->
                Gradient(0xFF8B74FFL, 0xFF4A32D4L)
            key == ElderGuard.ACTION_SMS -> Gradient(0xFF35A7FFL, 0xFF1466C9L)
            key == ElderGuard.ACTION_CAMERA -> Gradient(0xFF7A8794L, 0xFF3A4653L)
            key == ElderGuard.ACTION_WX_RECEIVE_QR -> Gradient(0xFF27C77AL, 0xFF0A7A48L)
            key == ElderGuard.ACTION_WX_SCAN -> Gradient(0xFF1FCAB0L, 0xFF0A7F84L)
            key == ElderGuard.ACTION_WX_PAY -> Gradient(0xFF17B36BL, 0xFF076238L)
            key == ElderGuard.ACTION_ALIPAY_RECEIVE_QR -> Gradient(0xFF3389FFL, 0xFF0B3FB8L)
            key == ElderGuard.ACTION_ALIPAY_SCAN -> Gradient(0xFF3B95FFL, 0xFF0D47C9L)
            key == ElderGuard.ACTION_ALIPAY_PAY -> Gradient(0xFF2D7DF2L, 0xFF0A379EL)
            key == ElderGuard.ACTION_INFO -> Gradient(0xFF6C82FFL, 0xFF2938A0L)
            key == ElderGuard.ACTION_TORCH -> Gradient(0xFFFFC24AL, 0xFFB45309L)
            key == ElderGuard.ACTION_BRIGHTNESS -> Gradient(0xFFFFB65CL, 0xFFC26A0EL)
            key == ElderGuard.ACTION_NIGHT -> Gradient(0xFF6B6CFFL, 0xFF24246EL)
            key == ElderGuard.ACTION_MISSED -> Gradient(0xFFFF6B6BL, 0xFFC62828L)
            key == ElderGuard.ACTION_DIALPAD -> Gradient(0xFF4FA3FFL, 0xFF1B5FC7L)
            key == ElderGuard.ACTION_TODAY -> Gradient(0xFFFF8E72L, 0xFFD14B5AL)
            key == ElderGuard.ACTION_TIME_SPEECH -> Gradient(0xFF2DD4BFL, 0xFF0F766EL)
            key == ElderGuard.ACTION_VOLUME_UP -> Gradient(0xFF4FA3FFL, 0xFF1B5FC7L)
            key == ElderGuard.ACTION_RING_UP -> Gradient(0xFF27C77AL, 0xFF0A7A48L)
            key == ElderGuard.ACTION_MEDIA_UP -> Gradient(0xFF35A7FFL, 0xFF1466C9L)
            key == ElderGuard.ACTION_VOLUME_DOWN -> Gradient(0xFFFFB13BL, 0xFFC25E0AL)
            key.startsWith("@") -> Gradient(0xFF6E7F93L, 0xFF2F3B4AL)
            else -> Gradient(0xFF2A2E3CL, 0xFF10131AL)
        }
    }

    /** 两色线性混合（t=0 取 from，t=1 取 to），保留不透明 alpha */
    fun blendArgb(from: Long, to: Long, t: Float): Long {
        val f = t.coerceIn(0f, 1f)
        fun ch(shift: Int): Long {
            val a = (from ushr shift) and 0xFFL
            val b = (to ushr shift) and 0xFFL
            return (a * (1f - f) + b * f).toLong().coerceIn(0L, 255L)
        }
        return (0xFFL shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    // —— 网格几何（纯函数，单位 dp；与界面 LazyVerticalGrid 的排布保持一致） ——

    /** 行数：手机 2 列，平板上按传入列数动态计算 */
    fun rows(count: Int, columns: Int = GRID_COLUMNS): Int {
        val cols = columns.coerceAtLeast(1)
        return if (count <= 0) 0 else (count + cols - 1) / cols
    }

    /** 正方形磁贴边长：容器宽减去缝隙后按列数平分（异常值回落 60dp） */
    fun tileWidthDp(
        containerWidthDp: Float,
        gapDp: Float = GRID_GAP_DP,
        columns: Int = GRID_COLUMNS,
    ): Float {
        val cols = columns.coerceAtLeast(1)
        val raw = (containerWidthDp - (cols - 1) * gapDp) / cols
        return if (raw.isFinite() && raw >= 40f) raw else 60f
    }

    /** 块下标签字号（随字号档位放大，封顶 22sp 防止撑出两列） */
    fun labelSp(fontTier: Int): Float {
        val scale = when (fontTier.coerceIn(0, 2)) {
            1 -> 1.16f
            2 -> 1.32f
            else -> 1f
        }
        return (16f * scale).coerceAtMost(22f)
    }

    /** 标签区总高（上方间距 + 单行文字） */
    fun labelBlockDp(fontTier: Int): Float = LABEL_TOP_GAP_DP + labelSp(fontTier) * 1.25f

    /** 单行（块 + 标签）高度 */
    fun rowHeightDp(tileWidthDp: Float, fontTier: Int): Float = tileWidthDp + labelBlockDp(fontTier)

    /** 每行在内容坐标系里的 (top, bottom)，供露出下一行半截的视口高度计算使用 */
    fun rowBounds(
        tileWidthDp: Float,
        fontTier: Int,
        rowCount: Int,
        rowGapDp: Float = ROW_GAP_DP,
    ): List<Pair<Float, Float>> {
        if (rowCount <= 0) return emptyList()
        val rowH = rowHeightDp(tileWidthDp, fontTier)
        return (0 until rowCount).map { i ->
            val top = i * (rowH + rowGapDp)
            top to (top + rowH)
        }
    }
}
