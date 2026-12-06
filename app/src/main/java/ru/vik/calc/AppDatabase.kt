package ru.vik.calc

import androidx.room.*

/** Категория по умолчанию для позиций без явно заданной категории. */
const val DEFAULT_CATEGORY = "Прочее"

// 1. Таблица с ценами (Справочник)
@Entity(tableName = "price_list")
data class PriceItem(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val price: Int,
    val isPerMeter: Boolean,
    val category: String = DEFAULT_CATEGORY
)

// 2. Замер: сумма, состав сметы и заполненный чек-лист (JSON)
@Entity(tableName = "measurements")
data class Measurement(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val date: Long,
    val totalSum: Int,
    val details: String,
    val clientName: String = "",
    val address: String = "",
    val checklist: String = ""
)

// ВАЖНО: методы DAO намеренно НЕ suspend.
// KSP2 (KSP 2.x) падает с "unexpected jvm signature V" на suspend-функциях,
// возвращающих Unit (google/ksp#2957). Фоновое выполнение обеспечивается
// на стороне экранов через Dispatchers.IO.
@Dao
interface PriceDao {
    @Query("SELECT * FROM price_list")
    fun getAll(): List<PriceItem>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertAll(items: List<PriceItem>)

    @Insert
    fun insert(item: PriceItem): Long

    @Update
    fun update(item: PriceItem)

    @Delete
    fun delete(item: PriceItem)
}

@Dao
interface MeasurementDao {
    @Query("SELECT * FROM measurements ORDER BY date DESC")
    fun getAll(): List<Measurement>

    @Query("SELECT * FROM measurements WHERE id = :id")
    fun getById(id: Int): Measurement?

    @Insert
    fun insert(measurement: Measurement)

    @Update
    fun update(measurement: Measurement)

    @Delete
    fun delete(measurement: Measurement)
}

// База данных (версия 4: чек-лист, клиент, адрес)
@Database(entities = [PriceItem::class, Measurement::class], version = 4, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun priceDao(): PriceDao
    abstract fun measurementDao(): MeasurementDao
}
