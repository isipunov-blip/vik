package ru.vik.calc

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

/** Строка списка справочника: заголовок категории, позиция или строка «добавить». */
sealed class PriceRow {
    data class Header(val title: String) : PriceRow()
    data class Entry(val item: PriceItem) : PriceRow()
    data class Add(val category: String) : PriceRow()
}

class PriceAdapter(
    private var rows: List<PriceRow>,
    private val onClick: (PriceItem) -> Unit,
    private val onLongClick: (PriceItem) -> Unit,
    private val onAdd: (String) -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    companion object {
        private const val TYPE_HEADER = 0
        private const val TYPE_ITEM = 1
        private const val TYPE_ADD = 2
    }

    class HeaderHolder(view: View) : RecyclerView.ViewHolder(view) {
        val title: TextView = view.findViewById(R.id.tvCategoryTitle)
    }

    class PriceViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val name: TextView = view.findViewById(R.id.tvItemName)
        val price: TextView = view.findViewById(R.id.tvItemPrice)
    }

    class AddHolder(view: View) : RecyclerView.ViewHolder(view) {
        val label: TextView = view.findViewById(R.id.tvAddPrice)
    }

    override fun getItemViewType(position: Int): Int = when (rows[position]) {
        is PriceRow.Header -> TYPE_HEADER
        is PriceRow.Entry -> TYPE_ITEM
        is PriceRow.Add -> TYPE_ADD
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            TYPE_HEADER -> HeaderHolder(inflater.inflate(R.layout.item_price_header, parent, false))
            TYPE_ADD -> AddHolder(inflater.inflate(R.layout.item_price_add, parent, false))
            else -> PriceViewHolder(inflater.inflate(R.layout.item_price, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val row = rows[position]) {
            is PriceRow.Header -> (holder as HeaderHolder).title.text = row.title
            is PriceRow.Entry -> {
                val vh = holder as PriceViewHolder
                val item = row.item
                vh.name.text = item.name
                val suffix = if (item.isPerMeter) " ₽/м" else " ₽"
                vh.price.text = "${item.price}$suffix"
                vh.itemView.setOnClickListener { onClick(item) }
                vh.itemView.setOnLongClickListener {
                    onLongClick(item)
                    true
                }
            }
            is PriceRow.Add -> {
                (holder as AddHolder).label.text = "＋ Добавить в «${row.category}»"
                holder.itemView.setOnClickListener { onAdd(row.category) }
            }
        }
    }

    override fun getItemCount() = rows.size

    /** Обновляет список после добавления, изменения или удаления позиций. */
    fun updateRows(newRows: List<PriceRow>) {
        rows = newRows
        notifyDataSetChanged()
    }
}
