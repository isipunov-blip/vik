package ru.vik.calc

/** Тип поля в чек-листе. */
enum class FieldType { TEXT, NUMBER, DECIMAL, CHOICE, PHOTO }

/**
 * Один параметр замера.
 * @param hint серая подсказка под полем (в Excel — колонка «Примечание»)
 */
data class ChecklistField(
    val id: String,
    val label: String,
    val type: FieldType,
    val hint: String? = null,
    val options: List<String> = emptyList(),
    val unit: String? = null
)

data class ChecklistSection(
    val id: String,
    val title: String,
    val fields: List<ChecklistField>
)

/** Чек-лист замера: 9 разделов в порядке выезда. */
object ChecklistSchema {

    val sections: List<ChecklistSection> = listOf(

        ChecklistSection(
            id = "client", title = "1. Клиент и объект",
            fields = listOf(
                ChecklistField("client_name", "Имя клиента / телефон", FieldType.TEXT),
                ChecklistField("address", "Адрес (город, улица, дом, кв.)", FieldType.TEXT),
                ChecklistField("floor", "Этаж / есть ли лифт (грузовой?)", FieldType.TEXT),
                ChecklistField("house_type", "Тип дома", FieldType.CHOICE,
                    options = listOf("панель", "кирпич", "монолит")),
                ChecklistField("glazing", "Тип остекления", FieldType.CHOICE,
                    options = listOf("обычное", "витраж")),
                ChecklistField("renovation", "Идёт ли ремонт сейчас (стадия)", FieldType.TEXT),
                ChecklistField("access", "Доступ: домофон, парковка, закрытый двор", FieldType.TEXT)
            )
        ),

        ChecklistSection(
            id = "equipment", title = "2. Оборудование",
            fields = listOf(
                ChecklistField("model", "Модель / бренд (если выбрана)", FieldType.TEXT),
                ChecklistField("area", "Площадь помещения, м²", FieldType.DECIMAL, unit = "м²"),
                ChecklistField("ceiling_h", "Высота потолков, м", FieldType.DECIMAL, unit = "м"),
                ChecklistField("sunny", "Солнечная сторона / большие окна?", FieldType.CHOICE,
                    options = listOf("Да", "Нет")),
                ChecklistField("buyer", "Кто покупает оборудование", FieldType.CHOICE,
                    options = listOf("клиент", "компания"))
            )
        ),

        ChecklistSection(
            id = "indoor", title = "3. Внутренний блок",
            fields = listOf(
                ChecklistField("wall", "Стена монтажа (какая комната, какая стена)", FieldType.TEXT),
                ChecklistField("wall_material", "Материал стены", FieldType.CHOICE,
                    options = listOf("бетон", "кирпич", "ГКЛ", "пеноблок")),
                ChecklistField("ceiling_gap", "Расстояние до потолка (после монтажа), см",
                    FieldType.NUMBER, hint = "не менее 10–15 см: меньше — плохо снимаются фильтры"),
                ChecklistField("side_gap", "Отступ слева/справа от блока, см",
                    FieldType.NUMBER, hint = "не менее 15 см"),
                ChecklistField("install_height", "Высота установки блока от пола, м",
                    FieldType.DECIMAL, hint = "оптимально 2,0–2,3 м"),
                ChecklistField("airflow", "Куда направлен поток (диван / кровать / рабочее место?)",
                    FieldType.TEXT, hint = "блок не должен дуть на людей"),
                ChecklistField("behind_wall", "Что за стеной монтажа (соседи / улица)",
                    FieldType.TEXT, hint = "риск шума и вибрации — предупредить клиента"),
                ChecklistField("hidden_comm", "Скрытые коммуникации в стене (проверить)",
                    FieldType.CHOICE, options = listOf("Да", "Нет", "Не проверено"),
                    hint = "проводка, трубы — проверить перед сверлением"),
                ChecklistField("photo_indoor", "Фото места установки", FieldType.PHOTO)
            )
        ),

        ChecklistSection(
            id = "outdoor", title = "4. Наружный блок",
            fields = listOf(
                ChecklistField("place", "Место установки", FieldType.CHOICE,
                    options = listOf("фасад", "балкон", "крыша", "земля")),
                ChecklistField("facade_type", "Тип фасада", FieldType.CHOICE,
                    options = listOf("штукатурка", "вентфасад", "утеплитель"),
                    hint = "вентфасад — нужен спецкрепёж или рама"),
                ChecklistField("load_capacity", "Несущая способность стены — норм?", FieldType.CHOICE,
                    options = listOf("Да", "Нет", "Требует проверки")),
                ChecklistField("access_out", "Доступ к месту: с окна / балкона / нужны леса?", FieldType.TEXT),
                ChecklistField("height_work", "Нужны ли высотные работы?", FieldType.CHOICE,
                    options = listOf("Да", "Нет"),
                    hint = "если да — отдельная бригада и согласование"),
                ChecklistField("zone_below", "Длина зоны внизу (газон / тротуар / парковка)",
                    FieldType.TEXT, hint = "риск уронить блок или инструмент"),
                ChecklistField("uk_requirements", "Требования УК / ТСЖ к внешнему виду",
                    FieldType.TEXT, hint = "фасадная сетка, запрет выступа"),
                ChecklistField("below_wall", "Что за стеной снизу (соседи, вход, детская)",
                    FieldType.TEXT, hint = "шум и капли дренажа"),
                ChecklistField("photo_outdoor", "Фото места установки", FieldType.PHOTO)
            )
        ),

        ChecklistSection(
            id = "route", title = "5. Трасса (фреон + кабель)",
            fields = listOf(
                ChecklistField("laying", "Способ прокладки", FieldType.CHOICE,
                    options = listOf("штроба", "короб", "гофра", "фальшстена")),
                ChecklistField("route_length", "Фактическая длина трассы, м (по пути прокладки)",
                    FieldType.DECIMAL, hint = "мерить по стенам, а не по прямой"),
                ChecklistField("bends", "Количество поворотов / изгибов", FieldType.NUMBER,
                    hint = "каждый поворот — риск залома трубы"),
                ChecklistField("wall_thickness", "Толщина стены на выход, м", FieldType.DECIMAL,
                    hint = "панель: возможна арматура"),
                ChecklistField("dust_free", "Сверление с пылеудалением? (чистовая отделка)",
                    FieldType.CHOICE, options = listOf("Да", "Нет")),
                ChecklistField("route_desc", "Путь трассы по стенам (описать кратко)",
                    FieldType.TEXT, hint = "напр.: блок → вниз → вправо 2 м → отверстие"),
                ChecklistField("pipes", "Диаметры труб по модели (1/4\"–3/8\" и т.п.)",
                    FieldType.TEXT, hint = "смотреть по паспорту модели"),
                ChecklistField("photo_route", "Схема трассы нарисована / фото", FieldType.PHOTO)
            )
        ),

        ChecklistSection(
            id = "drain", title = "6. Дренаж",
            fields = listOf(
                ChecklistField("drain_to", "Куда отводим", FieldType.CHOICE,
                    options = listOf("канализация", "улица", "стояк")),
                ChecklistField("drain_length", "Длина дренажной трассы, м", FieldType.DECIMAL),
                ChecklistField("slope", "Есть ли уклон для самотёка (1–3 см/м)?", FieldType.CHOICE,
                    options = listOf("Да", "Нет"), hint = "нет уклона → нужна помпа"),
                ChecklistField("pump", "Нужна дренажная помпа?", FieldType.CHOICE,
                    options = listOf("Да", "Нет")),
                ChecklistField("sewer_point", "Точка врезки в канализацию есть?", FieldType.CHOICE,
                    options = listOf("Да", "Нет")),
                ChecklistField("photo_drain", "Фото точки дренажа", FieldType.PHOTO)
            )
        ),

        ChecklistSection(
            id = "electric", title = "7. Электрика",
            fields = listOf(
                ChecklistField("power_point", "Точка подключения", FieldType.CHOICE,
                    options = listOf("розетка рядом", "новая", "щиток")),
                ChecklistField("power", "Мощность модели по паспорту / ток, А", FieldType.TEXT),
                ChecklistField("dedicated_line", "Есть ли выделенная линия / запас в автомате?",
                    FieldType.CHOICE, options = listOf("Да", "Нет")),
                ChecklistField("cable_section", "Сечение кабеля (если новая линия)", FieldType.TEXT,
                    hint = "сверить с паспортом модели"),
                ChecklistField("panel_distance", "Расстояние до щитка, м (если нужна линия)",
                    FieldType.DECIMAL),
                ChecklistField("voltage_drops", "Просадки напряжения в сети бывают?", FieldType.CHOICE,
                    options = listOf("Да", "Нет", "Неизвестно"),
                    hint = "если да — предложить стабилизатор"),
                ChecklistField("photo_electric", "Фото щитка / розетки", FieldType.PHOTO)
            )
        ),

        ChecklistSection(
            id = "extras", title = "8. Допы и логистика",
            fields = listOf(
                ChecklistField("brackets", "Кронштейны", FieldType.CHOICE,
                    options = listOf("обычные", "усиленные", "рама")),
                ChecklistField("decorative_box", "Декоративный короб нужен?", FieldType.CHOICE,
                    options = listOf("Да", "Нет")),
                ChecklistField("winter_kit", "Зимний комплект / обогрев поддона", FieldType.CHOICE,
                    options = listOf("Да", "Нет")),
                ChecklistField("wifi", "Wi-Fi модуль / доп. опции", FieldType.CHOICE,
                    options = listOf("Да", "Нет")),
                ChecklistField("cover_furniture", "Укрытие мебели и пола (чистовой ремонт)",
                    FieldType.CHOICE, options = listOf("Да", "Нет")),
                ChecklistField("lift", "Подъём: лифт / этаж / узкие лестницы", FieldType.TEXT),
                ChecklistField("parking", "Парковка для бригады у подъезда", FieldType.TEXT),
                ChecklistField("install_date", "Дата и окно монтажа (согласовано с клиентом)",
                    FieldType.TEXT),
                ChecklistField("neighbors", "Соседи сверху предупреждены (если штроба)",
                    FieldType.CHOICE, options = listOf("Да", "Нет"))
            )
        ),

        ChecklistSection(
            id = "summary", title = "9. Итог замера",
            fields = listOf(
                ChecklistField("client_does", "Что делает клиент сам (штроба / электрика / прочее)",
                    FieldType.TEXT, hint = "зафиксировать письменно"),
                ChecklistField("brigade_does", "Что делает бригада", FieldType.TEXT),
                ChecklistField("wishes", "Особые пожелания клиента", FieldType.TEXT),
                ChecklistField("risks", "Риски / спорные моменты", FieldType.TEXT,
                    hint = "напр.: вентфасад, нет доступа, шум"),
                ChecklistField("signature", "Замерщик: подпись / фотоотчёт отправлен",
                    FieldType.CHOICE, options = listOf("Да", "Нет"))
            )
        )
    )

    /** Все поля одним списком — для просмотра и экспорта. */
    fun allFields(): List<ChecklistField> = sections.flatMap { it.fields }

    fun field(id: String): ChecklistField? = allFields().firstOrNull { it.id == id }

    /** 7 главных правил замерщика (второй лист Excel). */
    val tips: List<String> = listOf(
        "Трассу мерить по фактическому пути прокладки по стенам, а не по прямой — метраж «на глаз» всегда занижен на 20–30%.",
        "Всегда спрашивать про предстоящий ремонт: трасса в короб поверх свежего ремонта — главный источник скандалов.",
        "Дренаж проверять до монтажа: есть ли уклон для самотёка и куда физически отводить воду.",
        "Электрику проверять на замере: мощность модели, автомат, сечение — иначе сюрприз в день монтажа.",
        "Что за стеной монтажа — спальня соседей? Предупредить о шуме наружного блока заранее.",
        "Минимум 5 фото: место внутреннего блока, фасад, путь трассы, щиток/розетка, проблемное место.",
        "Зафиксировать письменно, что делает клиент сам и что делает бригада — до начала работ."
    )
}
