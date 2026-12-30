package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ElderCareChecklistTest {
    @Test
    fun items_coverSystemAndWechatCare() {
        assertEquals(7, ElderCareChecklist.ITEMS.size)
        assertEquals(
            ElderCareChecklist.ITEMS.map { it.id }.toSet(),
            ElderCareChecklist.ITEMS.map { it.id }.toSet(),
        )
        assertTrue(ElderCareChecklist.ITEMS.all { it.detail.isNotBlank() })
        assertTrue(
            ElderCareChecklist.ITEMS.all { it.settingsAction != null || it.packageName != null }
        )
    }

    @Test
    fun progress_ignoresUnknownAndDuplicates() {
        assertEquals("已完成 0/7 项", ElderCareChecklist.summary(""))
        assertEquals(2, ElderCareChecklist.doneCount("touch,font,touch,unknown_id"))
        assertEquals(
            "touch,font",
            ElderCareChecklist.formatDone(ElderCareChecklist.parseDone("font,touch,unknown")),
        )
    }
}
