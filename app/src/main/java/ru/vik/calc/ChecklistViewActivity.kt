package ru.vik.calc

import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.os.Bundle
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Просмотр сохранённого замера: чек-лист, фото и состав сметы. */
class ChecklistViewActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_ID = "measurement_id"
    }

    private lateinit var content: FrameLayout
    private var measurement: Measurement? = null
    private val answers = mutableMapOf<String, String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_checklist_view)
        applySystemBarInsets()

        content = findViewById(R.id.contentContainer)
        val title = findViewById<TextView>(R.id.tvTitle)
        findViewById<Button>(R.id.btnShare).setOnClickListener { share() }
        findViewById<android.view.View>(R.id.btnBackTop).apply {
            setOnClickListener { finish() }
            post { clearFocus() }
        }

        val id = intent.getIntExtra(EXTRA_ID, -1)

        lifecycleScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                if (id > 0) DatabaseHelper.get(this@ChecklistViewActivity).measurementDao().getById(id) else null
            }
            if (loaded == null) {
                finish()
                return@launch
            }
            measurement = loaded
            title.text = "Замер · ${formatDate(loaded.date)}"
            parseAnswers(loaded.checklist)
            render(loaded)
        }
    }

    private fun parseAnswers(json: String) {
        if (json.isBlank()) return
        try {
            val obj = JSONObject(json)
            obj.keys().forEach { key -> answers[key] = obj.optString(key, "") }
        } catch (_: Exception) {
            // повреждённый JSON — просто покажем смету
        }
    }

    private fun render(m: Measurement) {
        content.removeAllViews()
        val scroll = ScrollView(this)
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(24))
        }

        column.addView(sectionHeader("Клиент"))
        column.addView(valueRow("Имя / телефон", m.clientName.ifBlank { "—" }))
        column.addView(valueRow("Адрес", m.address.ifBlank { "—" }))

        if (answers.isEmpty()) {
            column.addView(sectionHeader("Состав сметы"))
            column.addView(bodyText(m.details.ifBlank { "Состав работ не сохранён" }))
        } else {
            ChecklistSchema.sections.forEach { section ->
                val filled = section.fields.filter { field ->
                    val value = answers[field.id].orEmpty()
                    value.isNotBlank()
                }
                if (filled.isEmpty()) return@forEach

                column.addView(sectionHeader(section.title))
                filled.forEach { field ->
                    if (field.type == FieldType.PHOTO) {
                        column.addView(photoBlock(field, answers[field.id].orEmpty()))
                    } else {
                        column.addView(valueRow(field.label, answers[field.id].orEmpty()))
                    }
                }
            }
        }

        column.addView(sectionHeader("Смета"))
        column.addView(bodyText(m.details.ifBlank { "Состав работ не сохранён" }))
        column.addView(TextView(this).apply {
            text = "Итого: ${m.totalSum} ₽"
            textSize = 20f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, dp(12), 0, 0)
        })

        scroll.addView(column)
        content.addView(scroll)
    }

    private fun sectionHeader(text: String): TextView = TextView(this).apply {
        this.text = text
        textSize = 16f
        setTypeface(typeface, Typeface.BOLD)
        setPadding(0, dp(18), 0, dp(6))
    }

    private fun bodyText(text: String): TextView = TextView(this).apply {
        this.text = text
        textSize = 14f
        setPadding(0, 0, 0, dp(4))
    }

    private fun valueRow(label: String, value: String): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(4), 0, dp(4))
        }
        row.addView(TextView(this).apply {
            text = label
            textSize = 12f
            alpha = 0.6f
        })
        row.addView(TextView(this).apply {
            text = value
            textSize = 15f
        })
        return row
    }

    private fun photoBlock(field: ChecklistField, path: String): LinearLayout {
        val block = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(6), 0, dp(6))
        }
        block.addView(TextView(this).apply {
            text = field.label
            textSize = 12f
            alpha = 0.6f
        })
        val file = File(path)
        if (path.isNotBlank() && file.exists()) {
            val opts = BitmapFactory.Options().apply { inSampleSize = 3 }
            val bmp = BitmapFactory.decodeFile(path, opts)
            block.addView(ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(220)
                )
                scaleType = ImageView.ScaleType.FIT_CENTER
                setImageBitmap(bmp)
                isClickable = true
                isFocusable = true
                contentDescription = "Открыть фото крупнее"
                setOnClickListener { PhotoViewer.show(this@ChecklistViewActivity, path) }
            })
            block.addView(TextView(this).apply {
                text = "Нажмите на фото, чтобы увеличить"
                textSize = 11f
                alpha = 0.5f
                setPadding(0, dp(4), 0, 0)
            })
        } else {
            block.addView(TextView(this).apply {
                text = "фото отсутствует"
                textSize = 13f
                alpha = 0.6f
            })
        }
        return block
    }

    private fun share() {
        val m = measurement ?: return
        val date = formatDate(m.date)
        val text = buildString {
            appendLine("Замер от $date")
            if (m.clientName.isNotBlank()) appendLine("Клиент: ${m.clientName}")
            if (m.address.isNotBlank()) appendLine("Адрес: ${m.address}")
            appendLine()

            if (answers.isNotEmpty()) {
                ChecklistSchema.sections.forEach { section ->
                    val filled = section.fields.filter { answers[it.id].orEmpty().isNotBlank() }
                    if (filled.isEmpty()) return@forEach
                    appendLine(section.title.uppercase())
                    filled.forEach { field ->
                        val value = if (field.type == FieldType.PHOTO) "снято" else answers[field.id]
                        appendLine("• ${field.label}: $value")
                    }
                    appendLine()
                }
            }

            appendLine("СМЕТА")
            if (m.details.isNotBlank()) appendLine(m.details)
            appendLine()
            appendLine("Итого: ${m.totalSum} ₽")
            append("— приложение «Вик»")
        }

        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Замер от $date")
            putExtra(Intent.EXTRA_TEXT, text)
        }
        startActivity(Intent.createChooser(send, "Поделиться замером"))
    }

    private fun formatDate(timestamp: Long): String =
        SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(timestamp))

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
