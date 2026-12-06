package ru.vik.calc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EstimateBuilderTest {

    @Test
    fun `пустой чек-лист дает только монтаж блоков`() {
        val result = EstimateBuilder.build(emptyMap())
        assertEquals(1.0, result["Внешний блок"]!!, 0.001)
        assertEquals(1.0, result["Внутренний блок"]!!, 0.001)
        assertNull(result["Длина трассы"])
        assertEquals(2, result.size)
    }

    @Test
    fun `длина трассы и штроба считаются по метрам`() {
        val result = EstimateBuilder.build(
            mapOf("route_length" to "5", "laying" to "штроба")
        )
        assertEquals(5.0, result["Длина трассы"]!!, 0.001)
        assertEquals(5.0, result["Штроба под трассу"]!!, 0.001)
        assertNull(result["Крепление трассы в коробе"])
    }

    @Test
    fun `короб вместо штробы не добавляет штробу`() {
        val result = EstimateBuilder.build(
            mapOf("route_length" to "4", "laying" to "короб")
        )
        assertEquals(4.0, result["Крепление трассы в коробе"]!!, 0.001)
        assertNull(result["Штроба под трассу"])
    }

    @Test
    fun `запятая в числе и отсутствие уклона добавляют помпу`() {
        val result = EstimateBuilder.build(
            mapOf("drain_length" to "3,5", "slope" to "Нет", "laying" to "штроба")
        )
        assertEquals(3.5, result["Штроба под дренаж"]!!, 0.001)
        assertEquals(1.0, result["Помпа"]!!, 0.001)
    }

    @Test
    fun `высотные работы и зимний комплект`() {
        val result = EstimateBuilder.build(
            mapOf("height_work" to "Да", "winter_kit" to "Да")
        )
        assertEquals(1.0, result["Работа на высоте свыше 3 м"]!!, 0.001)
        assertEquals(1.0, result["Зимний комплект"]!!, 0.001)
    }

    @Test
    fun `рама вместо обычных кронштейнов`() {
        val result = EstimateBuilder.build(mapOf("brackets" to "рама"))
        assertEquals(1.0, result["Крепление на траверсы"]!!, 0.001)
    }

    @Test
    fun `некорректное число не ломает расчет`() {
        val result = EstimateBuilder.build(mapOf("route_length" to "abc"))
        assertNull(result["Длина трассы"])
        assertEquals(1.0, result["Внешний блок"]!!, 0.001)
    }
}
