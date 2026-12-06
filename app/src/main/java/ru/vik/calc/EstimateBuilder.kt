package ru.vik.calc

/**
 * Автоподстановка сметы из ответов чек-листа.
 * Вынесено из Activity, чтобы покрывать правилами тестами.
 */
object EstimateBuilder {

    fun build(answers: Map<String, String>): Map<String, Double> {
        val result = mutableMapOf<String, Double>()

        fun add(name: String, qty: Double) {
            if (qty > 0) result[name] = (result[name] ?: 0.0) + qty
        }

        fun num(id: String): Double =
            answers[id]?.replace(',', '.')?.trim()?.toDoubleOrNull() ?: 0.0

        // базовый монтаж блоков
        add("Внешний блок", 1.0)
        add("Внутренний блок", 1.0)

        if (answers["height_work"] == "Да") add("Работа на высоте свыше 3 м", 1.0)
        if (answers["brackets"] == "рама") add("Крепление на траверсы", 1.0)

        val routeLen = num("route_length")
        if (routeLen > 0) add("Длина трассы", routeLen)
        if (answers["laying"] == "штроба" && routeLen > 0) add("Штроба под трассу", routeLen)
        if (answers["laying"] == "короб" && routeLen > 0) add("Крепление трассы в коробе", routeLen)

        val drainLen = num("drain_length")
        if (answers["laying"] == "штроба" && drainLen > 0) add("Штроба под дренаж", drainLen)
        if (answers["pump"] == "Да" || answers["slope"] == "Нет") add("Помпа", 1.0)

        if (answers["winter_kit"] == "Да") add("Зимний комплект", 1.0)

        return result
    }
}
