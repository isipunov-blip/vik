package ru.vik.calc

import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.EditText
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

data class SelectedItem(val item: PriceItem, var quantity: Double)

class MeasurementAdapter(
    private val items: List<PriceItem>,
    private val onTotalChanged: (Double) -> Unit
) : RecyclerView.Adapter<MeasurementAdapter.MeasurementViewHolder>() {

    private val selectedItems = mutableMapOf<Int, SelectedItem>()

    class MeasurementViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val checkBox: CheckBox = view.findViewById(R.id.cbItem)
        val priceText: TextView = view.findViewById(R.id.tvPrice)
        val quantityInput: EditText = view.findViewById(R.id.etQuantity)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MeasurementViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_measurement, parent, false)
        return MeasurementViewHolder(view)
    }

    override fun onBindViewHolder(holder: MeasurementViewHolder, position: Int) {
        val item = items[position]
        val itemId = item.id

        // 1. Отключаем старые слушатели
        holder.checkBox.setOnCheckedChangeListener(null)
        // Удаляем старый TextWatcher (если он был) - это ключ к решению!
        if (holder.quantityInput.tag != null) {
            holder.quantityInput.removeTextChangedListener(holder.quantityInput.tag as TextWatcher)
        }

        // 2. Принудительно сбрасываем состояние строки
        holder.checkBox.isChecked = false
        holder.quantityInput.setText("")
        holder.quantityInput.isEnabled = false

        // 3. Заполняем статическими данными
        holder.checkBox.text = item.name
        val suffix = if (item.isPerMeter) " ₽/м" else " ₽"
        holder.priceText.text = "${item.price}$suffix"

        // 4. Восстанавливаем состояние из памяти
        val selectedItem = selectedItems[itemId]
        if (selectedItem != null) {
            holder.checkBox.isChecked = true
            holder.quantityInput.isEnabled = true
            holder.quantityInput.setText(selectedItem.quantity.toString())
        }

        // 5. Создаем и прикрепляем НОВЫЙ TextWatcher
        val watcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                if (holder.checkBox.isChecked) {
                    val newQty = s?.toString()?.toDoubleOrNull() ?: 0.0
                    selectedItems[itemId] = SelectedItem(item, newQty)
                    calculateTotal()
                }
            }
            override fun afterTextChanged(s: Editable?) {}
        }
        holder.quantityInput.addTextChangedListener(watcher)
        // Сохраняем ссылку на слушатель в tag, чтобы потом удалить
        holder.quantityInput.tag = watcher

        // 6. Слушатель галочки
        holder.checkBox.setOnCheckedChangeListener { _, isChecked ->
            holder.quantityInput.isEnabled = isChecked
            if (isChecked) {
                val currentQty = holder.quantityInput.text.toString().toDoubleOrNull() ?: 0.0
                selectedItems[itemId] = SelectedItem(item, currentQty)
            } else {
                selectedItems.remove(itemId)
                holder.quantityInput.setText("")
            }
            calculateTotal()
        }
    }

    private fun calculateTotal() {
        var total = 0.0
        for (selected in selectedItems.values) {
            total += selected.item.price * selected.quantity
        }
        onTotalChanged(total)
    }

    override fun getItemCount() = items.size

    /** Возвращает выбранные позиции для сохранения в замер. */
    fun getSelectedItems(): List<SelectedItem> = selectedItems.values.toList()

    /**
     * Заполняет смету позициями автоматически (по названию работы).
     * Используется на шаге «Смета» после заполнения чек-листа.
     */
    fun preselect(nameToQuantity: Map<String, Double>) {
        selectedItems.clear()
        items.forEach { item ->
            val qty = nameToQuantity[item.name]
            if (qty != null && qty > 0) {
                selectedItems[item.id] = SelectedItem(item, qty)
            }
        }
        notifyDataSetChanged()
        calculateTotal()
    }
}