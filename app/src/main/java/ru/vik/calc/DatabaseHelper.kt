package ru.vik.calc

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object DatabaseHelper {

    @Volatile
    private var instance: AppDatabase? = null

    /** Миграция v2 -> v3: колонка категории в справочнике цен. */
    private val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE price_list ADD COLUMN category TEXT NOT NULL DEFAULT '$DEFAULT_CATEGORY'"
            )
        }
    }

    /** Миграция v3 -> v4: чек-лист замера, клиент и адрес. */
    private val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE measurements ADD COLUMN clientName TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE measurements ADD COLUMN address TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE measurements ADD COLUMN checklist TEXT NOT NULL DEFAULT ''")
        }
    }

    /** Возвращает единственный экземпляр базы данных (ленивое создание). */
    fun get(context: Context): AppDatabase {
        return instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "aircon_database"
            )
                .addMigrations(MIGRATION_2_3, MIGRATION_3_4)
                .build()
                .also { instance = it }
        }
    }

    /**
     * Наполняет прайс базовыми позициями при первом запуске
     * и восстанавливает категории у позиций, пришедших из старой версии БД.
     * Вызывать ТОЛЬКО из фонового потока (Dispatchers.IO) — делает запросы к БД.
     */
    @Synchronized
    fun seedIfEmpty(context: Context) {
        val dao = get(context).priceDao()
        if (dao.getAll().isEmpty()) {
            dao.insertAll(basePrices)
        } else {
            backfillCategories(dao)
        }
    }

    /**
     * После миграции у существующих позиций категория = DEFAULT_CATEGORY.
     * Проставляем правильные категории по названию, но только если пользователь
     * ещё не задал свою.
     */
    private fun backfillCategories(dao: PriceDao) {
        val wanted = basePrices.associate { it.name to it.category }
        dao.getAll().forEach { item ->
            val target = wanted[item.name]
            if (target != null && item.category == DEFAULT_CATEGORY) {
                dao.update(item.copy(category = target))
            }
        }
    }

    private val basePrices = listOf(
        // Оборудование
        PriceItem(name = "Внешний блок", price = 6000, isPerMeter = false, category = "Оборудование"),
        PriceItem(name = "Внутренний блок", price = 6000, isPerMeter = false, category = "Оборудование"),
        PriceItem(name = "Канальный кондиционер", price = 0, isPerMeter = false, category = "Оборудование"),
        PriceItem(name = "Кассетный кондиционер", price = 0, isPerMeter = false, category = "Оборудование"),

        // Комплектующие
        PriceItem(name = "Зимний комплект", price = 5000, isPerMeter = false, category = "Комплектующие"),
        PriceItem(name = "Помпа", price = 3000, isPerMeter = false, category = "Комплектующие"),

        // Трасса и штробы
        PriceItem(name = "Длина трассы", price = 2000, isPerMeter = true, category = "Трасса и штробы"),
        PriceItem(name = "Штроба под трассу", price = 1720, isPerMeter = true, category = "Трасса и штробы"),
        PriceItem(name = "Штроба под дренаж", price = 1400, isPerMeter = true, category = "Трасса и штробы"),
        PriceItem(name = "Крепление трассы в коробе", price = 500, isPerMeter = true, category = "Трасса и штробы"),
        PriceItem(name = "По потолку", price = 300, isPerMeter = true, category = "Трасса и штробы"),

        // Высотные работы
        PriceItem(name = "Работа на высоте свыше 3 м", price = 2000, isPerMeter = false, category = "Высотные работы"),
        PriceItem(name = "Работа в корзине", price = 8000, isPerMeter = false, category = "Высотные работы"),
        PriceItem(name = "Крепление на траверсы", price = 3000, isPerMeter = false, category = "Высотные работы"),
        PriceItem(name = "Разбор фасада", price = 5000, isPerMeter = false, category = "Высотные работы"),

        // Подъём блоков
        PriceItem(name = "Подъем внешнего блока вручную", price = 2000, isPerMeter = false, category = "Подъём блоков"),
        PriceItem(name = "Подъем внешнего блока полиспасом", price = 3000, isPerMeter = false, category = "Подъём блоков"),
        PriceItem(name = "Подъем внешнего блока краном", price = 6000, isPerMeter = false, category = "Подъём блоков")
    )
}
