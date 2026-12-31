package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** v1.4.6：求助短信附紧急信息卡「急救信息」摘要 */
class ElderSosSmsMedicalTest {

    @Test
    fun `摘要_只取已填的血型过敏病史`() {
        val card = ElderInfoCard(
            name = "张三",
            address = "幸福小区 3 号楼",
            bloodType = "O 型",
            allergies = "青霉素",
            diseases = "高血压",
        )
        assertEquals("急救信息：血型 O 型；过敏 青霉素；病史 高血压", ElderSosSms.medicalSummaryText(card))
    }

    @Test
    fun `摘要_全空或空卡返回null不凑数`() {
        assertNull(ElderSosSms.medicalSummaryText(ElderInfoCard()))
        assertNull(ElderSosSms.medicalSummaryText(ElderInfoCard(name = "张三", address = "幸福小区")))
        assertNull(ElderSosSms.medicalSummaryText(null))
    }

    @Test
    fun `摘要_超长字段截断到16字`() {
        val long = "a".repeat(30)
        val summary = ElderSosSms.medicalSummaryText(ElderInfoCard(allergies = long))!!
        assertTrue(summary.contains("a".repeat(16)))
        assertFalse(summary.contains("a".repeat(17)))
    }

    @Test
    fun `正文_急救信息附在位置行之后`() {
        val body = ElderSosSms.composeBody("当前位置：x", "急救信息：血型 O 型")
        assertTrue(body.contains("当前位置：x\n急救信息：血型 O 型"))
        // 不传摘要时正文与旧版完全一致（兼容旧调用）
        assertEquals(
            ElderSosSms.composeBody("当前位置：x"),
            ElderSosSms.composeBody("当前位置：x", null),
        )
        // 空白摘要等同不附
        assertEquals(
            ElderSosSms.composeBody("当前位置：x"),
            ElderSosSms.composeBody("当前位置：x", "  "),
        )
    }
}
