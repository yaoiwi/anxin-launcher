package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Test

class ElderReadAloudTest {
    @Test
    fun tileDescription_containsBadgeWhenPresent() {
        assertEquals("电话", ElderReadAloud.tileDescription("电话"))
        assertEquals("电话，有 3 条未处理", ElderReadAloud.tileDescription("电话", 3))
        assertEquals("电话，有 99 条未处理", ElderReadAloud.tileDescription("电话", 120))
    }

    @Test
    fun spokenPerson_readsNameAndLastFourDigitsOnly() {
        assertEquals("妈妈，号码尾号 5678", ElderReadAloud.spokenPerson("妈妈", "138 0000 5678"))
        assertEquals("妈妈", ElderReadAloud.spokenPerson("妈妈", "123"))
        assertEquals("妈妈", ElderReadAloud.spokenPerson("妈妈"))
    }

    @Test
    fun spokenMissed_andPinKeys() {
        assertEquals("没有未接来电", ElderReadAloud.spokenMissed(0))
        assertEquals("有 2 个未接来电，长按可朗读详情", ElderReadAloud.spokenMissed(2))
        assertEquals("数字 7", ElderReadAloud.pinKeyDescription("7"))
        assertEquals("清空密码输入", ElderReadAloud.pinKeyDescription("清空"))
        assertEquals("删除一位密码", ElderReadAloud.pinKeyDescription("删除"))
    }
}
