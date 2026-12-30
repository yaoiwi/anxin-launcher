package io.github.yaoiwi.anxinlauncher

/** 长辈桌面读屏语义与长按朗读文案（纯函数，JVM 可测）。 读屏时说明「控件是什么 + 有无未处理提醒」；长按家人/联系人朗读姓名与号码尾号， 方便确认对象，又不把完整号码念给旁人听。 */
object ElderReadAloud {
    private const val BADGE_CAP = 99

    fun tileDescription(label: String, badgeCount: Int = 0): String =
        if (badgeCount > 0) "$label，有 ${minOf(badgeCount, BADGE_CAP)} 条未处理" else label

    fun avatarDescription(name: String): String = "${name}的头像"

    fun spokenPerson(name: String, phone: String = ""): String {
        val digits = phone.filter { it.isDigit() }
        return if (digits.length >= 4) "$name，号码尾号 ${digits.takeLast(4)}" else name
    }

    fun spokenMissed(count: Int): String = if (count > 0) "有 $count 个未接来电，长按可朗读详情" else "没有未接来电"

    fun pinKeyDescription(key: String): String =
        when (key) {
            "清空" -> "清空密码输入"
            "删除" -> "删除一位密码"
            else -> if (key.length == 1 && key[0].isDigit()) "数字 $key" else key
        }
}
