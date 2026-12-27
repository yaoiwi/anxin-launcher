package io.github.yaoiwi.anxinlauncher

import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Calendar
import javax.xml.parsers.DocumentBuilderFactory

/** v0.15.47 单测：时间变更/升级重排、深睡延迟触发匹配、桌面权限缺口提示 */
class ElderV1547LogicTest {
    private fun at(h: Int, min: Int, sec: Int = 0): Long {
        val c = Calendar.getInstance()
        c.set(2026, Calendar.JANUARY, 15, h, min, sec)
        c.set(Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }

    @Test
    fun bootReceiver_reschedulesOnBootTimeZoneAndUpgrade() {
        assertTrue(ElderBootReceiver.shouldReschedule(Intent.ACTION_BOOT_COMPLETED))
        assertTrue(ElderBootReceiver.shouldReschedule(Intent.ACTION_TIME_CHANGED))
        assertTrue(ElderBootReceiver.shouldReschedule(Intent.ACTION_TIMEZONE_CHANGED))
        assertTrue(ElderBootReceiver.shouldReschedule(Intent.ACTION_MY_PACKAGE_REPLACED))
        assertFalse(ElderBootReceiver.shouldReschedule(Intent.ACTION_POWER_CONNECTED))
        assertFalse(ElderBootReceiver.shouldReschedule(null))
    }

    @Test
    fun bootReceiver_onlyClockChangesCancelStaleFollowUps() {
        assertTrue(ElderBootReceiver.isClockChange(Intent.ACTION_TIME_CHANGED))
        assertTrue(ElderBootReceiver.isClockChange(Intent.ACTION_TIMEZONE_CHANGED))
        assertFalse(ElderBootReceiver.isClockChange(Intent.ACTION_BOOT_COMPLETED))
        assertFalse(ElderBootReceiver.isClockChange(Intent.ACTION_MY_PACKAGE_REPLACED))
    }

    @Test
    fun manifest_declaresAllRescheduleBroadcastsWithoutBlockingBoot() {
        val f = listOf(File("src/main/AndroidManifest.xml"), File("app/src/main/AndroidManifest.xml"))
            .firstOrNull { it.exists() } ?: error("找不到 AndroidManifest.xml")
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(f)
        val filters = doc.getElementsByTagName("intent-filter")
        var bootFilterHasData = true
        var bootAction = false
        var tzAction = false
        var timeSetAction = false
        var replacedWithPackageData = false
        for (i in 0 until filters.length) {
            val filter = filters.item(i)
            val actions = mutableSetOf<String>()
            val children = filter.childNodes
            for (j in 0 until children.length) {
                val node = children.item(j)
                val name = node.nodeName
                if (name == "action") {
                    (node.attributes.getNamedItem("android:name")?.nodeValue)?.let { actions += it }
                }
            }
            val hasPackageData = (0 until children.length).any { j ->
                val node = children.item(j)
                node.nodeName == "data" &&
                    node.attributes.getNamedItem("android:scheme")?.nodeValue == "package"
            }
            if (Intent.ACTION_BOOT_COMPLETED in actions) {
                bootAction = true
                bootFilterHasData = hasPackageData || (0 until children.length).any { children.item(it).nodeName == "data" }
            }
            if (Intent.ACTION_TIME_CHANGED in actions) timeSetAction = true
            if (Intent.ACTION_TIMEZONE_CHANGED in actions) tzAction = true
            if (Intent.ACTION_MY_PACKAGE_REPLACED in actions && hasPackageData) replacedWithPackageData = true
        }
        assertTrue(bootAction && timeSetAction && tzAction && replacedWithPackageData)
        assertFalse("BOOT_COMPLETED 的 intent-filter 不能带 <data>，否则会被数据条件挡掉", bootFilterHasData)
    }

    @Test
    fun delayedMedAlarm_matchesByPlannedTimeNotActualTime() {
        val meds = listOf(ElderMed(id = "m1", name = "降压药", time = "08:00"))
        val plannedAt = at(8, 0, 0)
        val actualAt = at(8, 25, 0) // ROM 深睡延迟 25 分钟
        assertEquals(listOf("降压药"), ElderMedAlarmReceiver.dueMedNames(meds, plannedAt))
        assertTrue(ElderMedAlarmReceiver.dueMedNames(meds, actualAt).isEmpty())
    }

    @Test
    fun delayedReminderAlarm_matchesByPlannedTimeNotActualTime() {
        val r = ElderReminder(id = "r1", title = "复诊", time = "09:00", repeat = ReminderRepeat.DAILY)
        val plannedAt = at(9, 0, 0)
        val actualAt = at(9, 18, 0)
        assertEquals(listOf(r), ElderReminderAlarm.dueAt(listOf(r), plannedAt))
        assertTrue(ElderReminderAlarm.dueAt(listOf(r), actualAt).isEmpty())
    }

    @Test
    fun desktopBanner_coversNotificationAndFullScreenGaps() {
        val denied = ElderKeepAlive.Status(
            isDefaultHome = true,
            batteryIgnored = true,
            backgroundRestricted = false,
            notificationsOn = false,
            fullScreenIntentOn = false,
            fullScreenSettingAvailable = true,
        )
        val issues = ElderHomeWarnings.issues(denied)
        assertTrue(issues.contains("通知"))
        assertTrue(issues.contains("全屏提醒"))
        assertTrue(ElderHomeWarnings.banner(issues).contains("点这里处理"))
    }
}
