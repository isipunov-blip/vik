package ru.vik.calc

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class HistoryAdapter(
    private var items: List<Measurement>,
    private val onClick: (Measurement) -> Unit,
    private val onEdit: (Measurement) -> Unit,
    private val onDelete: (Measurement) -> Unit
) : RecyclerView.Adapter<HistoryAdapter.HistoryViewHolder>() {

    class HistoryViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val dateText: TextView = view.findViewById(R.id.tvHistoryDate)
        val sumText: TextView = view.findViewById(R.id.tvHistorySum)
        val detailsText: TextView = view.findViewById(R.id.tvHistoryDetails)
        val editButton: ImageButton = view.findViewById(R.id.btnEditHistory)
        val deleteButton: ImageButton = view.findViewById(R.id.btnDeleteHistory)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): HistoryViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_history, parent, false)
        return HistoryViewHolder(view)
    }

    override fun onBindViewHolder(holder: HistoryViewHolder, position: Int) {
        val item = items[position]
        val dateFormat = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())
        val date = dateFormat.format(Date(item.date))

        holder.dateText.text = if (item.clientName.isNotBlank()) {
            "${item.clientName} · $date"
        } else {
            date
        }
        holder.sumText.text = "${item.totalSum} ₽"

        holder.detailsText.text = when {
            item.address.isNotBlank() -> item.address
            item.checklist.isNotBlank() -> "чек-лист заполнен"
            else -> item.details.lines().firstOrNull { it.isNotBlank() } ?: "Без деталей"
        }

        holder.itemView.setOnClickListener { onClick(item) }
        holder.editButton.setOnClickListener { onEdit(item) }
        holder.deleteButton.setOnClickListener { onDelete(item) }
    }

    override fun getItemCount() = items.size

    /** Обновляет список после удаления или редактирования замера. */
    fun updateItems(newItems: List<Measurement>) {
        items = newItems
        notifyDataSetChanged()
    }
}
