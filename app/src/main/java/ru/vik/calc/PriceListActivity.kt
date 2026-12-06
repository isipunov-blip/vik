package ru.vik.calc

import android.app.AlertDialog
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class PriceListActivity : AppCompatActivity() {

    private lateinit var adapter: PriceAdapter
    private lateinit var dao: PriceDao
    private lateinit var recyclerView: RecyclerView
    private var allItems: List<PriceItem> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_price_list)
        applySystemBarInsets()

        dao = DatabaseHelper.get(this).priceDao()

        findViewById<android.view.View>(R.id.btnBackTop).apply {
            setOnClickListener { finish() }
            post { clearFocus() }
        }

        recyclerView = findViewById(R.id.recyclerViewPrices)
        recyclerView.layoutManager = LinearLayoutManager(this)

        adapter = PriceAdapter(
            emptyList(),
            onClick = { showEditDialog(it) },
            onLongClick = { confirmDelete(it) },
            onAdd = { category -> showAddDialog(category) }
        )
        recyclerView.adapter = adapter

        // Общая кнопка добавления — для новой категории или любой позиции
        findViewById<Button>(R.id.btnAddPrice).setOnClickListener { showAddDialog(null) }

        // Первичная загрузка: засев (если нужно) + чтение списка
        lifecycleScope.launch {
            val items = withContext(Dispatchers.IO) {
                DatabaseHelper.seedIfEmpty(this@PriceListActivity)
                dao.getAll()
            }
            applyItems(items)
        }
    }

    private fun applyItems(items: List<PriceItem>) {
        allItems = items
        adapter.updateRows(buildRows(items))
    }

    private fun reload() {
        lifecycleScope.launch {
            val items = withContext(Dispatchers.IO) { dao.getAll() }
            applyItems(items)
        }
    }

    /**
     * Разбивает позиции по категориям: заголовок, позиции по алфавиту
     * и строка «＋ Добавить в «Категория»» в конце каждой группы.
     */
    private fun buildRows(items: List<PriceItem>): List<PriceRow> {
        val rows = mutableListOf<PriceRow>()
        items
            .groupBy { it.category.ifBlank { DEFAULT_CATEGORY } }
            .toSortedMap(String.CASE_INSENSITIVE_ORDER)
            .forEach { (category, list) ->
                rows += PriceRow.Header("$category · ${list.size}")
                list.sortedBy { it.name.lowercase() }
                    .forEach { rows += PriceRow.Entry(it) }
                rows += PriceRow.Add(category)
            }
        return rows
    }

    private fun categories(): List<String> =
        allItems.map { it.category.ifBlank { DEFAULT_CATEGORY } }.distinct().sorted()

    // ---------- Добавление ----------

    /**
     * @param presetCategory если задана — новая позиция попадёт сразу в эту категорию
     * (пользователь может её изменить в поле «Категория»).
     */
    private fun showAddDialog(presetCategory: String?) {
        val view = layoutInflater.inflate(R.layout.dialog_price_item, null)
        val etName = view.findViewById<EditText>(R.id.etName)
        val etPrice = view.findViewById<EditText>(R.id.etPrice)
        val etCategory = view.findViewById<AutoCompleteTextView>(R.id.etCategory)
        val cbPerMeter = view.findViewById<CheckBox>(R.id.cbPerMeter)

        etCategory.setText(presetCategory ?: DEFAULT_CATEGORY)
        etCategory.setAdapter(
            ArrayAdapter(this, android.R.layout.simple_dropdown_item_1line, categories())
        )

        val title = if (presetCategory != null) {
            "Новая позиция · $presetCategory"
        } else {
            "Новая позиция"
        }

        val dialog = AlertDialog.Builder(this)
            .setTitle(title)
            .setView(view)
            .setPositiveButton("Добавить", null)
            .setNegativeButton("Отмена", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val name = etName.text.toString().trim()
                val price = etPrice.text.toString().trim().toIntOrNull()
                if (name.isEmpty()) {
                    toast("Введите название")
                    return@setOnClickListener
                }
                if (price == null || price < 0) {
                    toast("Введите корректную цену")
                    return@setOnClickListener
                }
                val category = etCategory.text.toString().trim().ifBlank { DEFAULT_CATEGORY }
                val item = PriceItem(
                    name = name,
                    price = price,
                    isPerMeter = cbPerMeter.isChecked,
                    category = category
                )
                lifecycleScope.launch {
                    withContext(Dispatchers.IO) { dao.insert(item) }
                    dialog.dismiss()
                    reload()
                    toast("Позиция добавлена")
                }
            }
        }
        dialog.show()
    }

    // ---------- Редактирование ----------

    private fun showEditDialog(item: PriceItem) {
        val view = layoutInflater.inflate(R.layout.dialog_price_item, null)
        val etName = view.findViewById<EditText>(R.id.etName)
        val etPrice = view.findViewById<EditText>(R.id.etPrice)
        val etCategory = view.findViewById<AutoCompleteTextView>(R.id.etCategory)
        val cbPerMeter = view.findViewById<CheckBox>(R.id.cbPerMeter)

        etName.setText(item.name)
        etPrice.setText(item.price.toString())
        etCategory.setText(item.category.ifBlank { DEFAULT_CATEGORY })
        etCategory.setAdapter(
            ArrayAdapter(this, android.R.layout.simple_dropdown_item_1line, categories())
        )
        cbPerMeter.isChecked = item.isPerMeter

        val dialog = AlertDialog.Builder(this)
            .setTitle("Изменить позицию")
            .setView(view)
            .setPositiveButton("Сохранить", null)
            .setNegativeButton("Отмена", null)
            .setNeutralButton("Удалить", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val name = etName.text.toString().trim()
                val price = etPrice.text.toString().trim().toIntOrNull()
                if (name.isEmpty()) {
                    toast("Введите название")
                    return@setOnClickListener
                }
                if (price == null || price < 0) {
                    toast("Введите корректную цену")
                    return@setOnClickListener
                }
                val updated = item.copy(
                    name = name,
                    price = price,
                    isPerMeter = cbPerMeter.isChecked,
                    category = etCategory.text.toString().trim().ifBlank { DEFAULT_CATEGORY }
                )
                lifecycleScope.launch {
                    withContext(Dispatchers.IO) { dao.update(updated) }
                    dialog.dismiss()
                    reload()
                    toast("Сохранено")
                }
            }
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                dialog.dismiss()
                confirmDelete(item)
            }
        }
        dialog.show()
    }

    // ---------- Удаление ----------

    private fun confirmDelete(item: PriceItem) {
        AlertDialog.Builder(this)
            .setTitle("Удалить позицию?")
            .setMessage("«${item.name}» будет удалена из справочника.")
            .setPositiveButton("Удалить") { _, _ ->
                lifecycleScope.launch {
                    withContext(Dispatchers.IO) { dao.delete(item) }
                    reload()
                    toast("Позиция удалена")
                }
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun toast(message: String) =
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
}
