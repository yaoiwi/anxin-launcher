package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ElderAboutTest {
    @Test
    fun `关于页链接指向本仓库`() {
        assertEquals("https://github.com/yaoiwi", ElderAboutContent.DEV_URL)
        assertEquals("https://github.com/yaoiwi/anxin-launcher", ElderAboutContent.REPO_URL)
        assertEquals(
            "https://github.com/yaoiwi/anxin-launcher/releases/latest",
            ElderAboutContent.RELEASES_URL,
        )
        assertEquals(
            "https://github.com/yaoiwi/anxin-launcher/issues",
            ElderAboutContent.ISSUES_URL,
        )
    }

    @Test
    fun `检查更新摘要带版本号`() {
        assertEquals(
            "当前版本 1.3.2 · 打开 GitHub Releases",
            ElderAboutContent.checkUpdateSummary("1.3.2"),
        )
    }

    @Test
    fun `使用说明覆盖核心功能与工作原理`() {
        val text = ElderAboutContent.usageText()
        listOf("磁贴", "微信", "紧急求助", "提醒", "报平安", "子女设置", "工作原理", "不联网")
            .forEach { keyword -> assertTrue("缺少：$keyword", text.contains(keyword)) }
    }

    @Test
    fun `隐私政策覆盖存储联网无障碍与删除`() {
        val text = ElderAboutContent.privacyText()
        listOf("不上传", "Open-Meteo", "无障碍", "通知使用权", "PBKDF2", "清空全部数据")
            .forEach { keyword -> assertTrue("缺少：$keyword", text.contains(keyword)) }
    }

    @Test
    fun `更新日志跳过维护说明并清理Markdown`() {
        val raw = "# 更新日志\n\n按版本倒序，每条一行；发版时在顶部追加 `## vX.Y.Z (YYYY-MM-DD)`，只列用户可感知的变化。" +
            "更早版本见 [Releases](https://github.com/yaoiwi/anxin-launcher/releases)。\n\n" +
            "## v1.3.2 (2026-12-31)\n- 修复**调大音量**播报（见 `ElderVolume`）\n\n" +
            "## v1.3.1 (2026-12-31)\n- 均匀步进\n"
        assertEquals(
            "## v1.3.2 (2026-12-31)\n• 修复调大音量播报（见 ElderVolume）\n" +
                "## v1.3.1 (2026-12-31)\n• 均匀步进",
            ElderAboutContent.displayChangelog(raw),
        )
        // 无版本行时原样保留正文（只去空行与行内标记）
        assertEquals("# 标题", ElderAboutContent.displayChangelog("# 标题\n\n\n"))
    }

    @Test
    fun `更新日志按版本分组供界面排版`() {
        val displayed = ElderAboutContent.displayChangelog(
            "## v1.4.15 (2027-01-01)\n- 2027新年快乐！\n- 修复图标**白边**\n\n" +
                "## v1.4.14 (2027-01-01)\n- 紧急求助双通道同时发送\n",
        )
        val entries = ElderAboutContent.parseChangelog(displayed)
        assertEquals(2, entries.size)
        assertEquals("v1.4.15 (2027-01-01)", entries[0].heading)
        assertEquals(listOf("2027新年快乐！", "修复图标白边"), entries[0].items)
        assertEquals("v1.4.14 (2027-01-01)", entries[1].heading)
        assertEquals(listOf("紧急求助双通道同时发送"), entries[1].items)
    }

    @Test
    fun `没有第三方许可全文入口`() {
        // 「开源项目与许可」摘要指向致谢弹窗，而不是单独的许可全文页面
        assertTrue(ElderAboutContent.OPEN_SOURCE_SUMMARY.contains("Miuix"))
    }
}
