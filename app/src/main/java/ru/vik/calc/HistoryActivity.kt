package ru.vik.calc

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class HistoryActivity : AppCompatActivity() {

    private lateinit var adapter: HistoryAdapter
    private lateinit var dao: MeasurementDao
    private lateinit var emptyView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_history)
        applySystemBarInsets()

        dao = DatabaseHelper.get(this).measurementDao()

        findViewById<android.view.View>(R.id.btnBackTop).apply {
            setOnClickListener { finish() }
            post { clearFocus() }
        }

        val recyclerView = findViewById<RecyclerView>(R.id.recyclerViewHistory)
        emptyView = findViewById(R.id.tvEmptyHistory)
        recyclerView.layoutManager = LinearLayoutManager(this)

        adapter = HistoryAdapter(
            emptyList(),
            onClick = { openMeasurement(it) },
            onEdit = { openForEdit(it) },
            onDelete = { confirmDelete(it) }
        )
        recyclerView.adapter = adapter
    }

    override fun onResume() {
        super.onResume()
        reload()
    }

    private fun reload() {
        lifecycleScope.launch {
            val measurements = withContext(Dispatchers.IO) { dao.getAll() }
            adapter.updateItems(measurements)
            emptyView.visibility = if (measurements.isEmpty()) View.VISIBLE else View.GONE
        }
    }

    /** Открывает карточку замера: чек-лист, фото и смету. */
    private fun openMeasurement(measurement: Measurement) {
        startActivity(
            Intent(this, ChecklistViewActivity::class.java)
                .putExtra(ChecklistViewActivity.EXTRA_ID, measurement.id)
        )
    }

    /** Открывает замер в мастере для правки любого пункта. */
    private fun openForEdit(measurement: Measurement) {
        startActivity(
            Intent(this, ChecklistActivity::class.java)
                .putExtra(ChecklistActivity.EXTRA_ID, measurement.id)
        )
    }

    /** Удаление замера — только после подтверждения. */
    private fun confirmDelete(measurement: Measurement) {
        val date = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())
            .format(Date(measurement.date))
        val who = if (measurement.clientName.isNotBlank()) {
            "${measurement.clientName}, $date"
        } else {
            date
        }

        AlertDialog.Builder(this)
            .setTitle("Удалить замер?")
            .setMessage("Замер «$who» на ${measurement.totalSum} ₽ будет удалён вместе с чек-листом.")
            .setPositiveButton("Удалить") { _, _ ->
                lifecycleScope.launch {
                    withContext(Dispatchers.IO) { dao.delete(measurement) }
                    reload()
                    Toast.makeText(this@HistoryActivity, "Замер удалён", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Отмена", null)
            .show()
    }
}
