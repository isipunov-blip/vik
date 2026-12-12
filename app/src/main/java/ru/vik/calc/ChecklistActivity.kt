package ru.vik.calc

import android.app.AlertDialog
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

/**
 * Мастер замера: 9 разделов чек-листа + шаг «Смета».
 * Смета собирается из ответов чек-листа и правится вручную.
 */
class ChecklistActivity : AppCompatActivity() {

    companion object {
        /** Передаётся, когда замер открыт на редактирование из истории. */
        const val EXTRA_ID = "measurement_id"
        private const val KEY_ESTIMATE = "__estimate"
    }

    private lateinit var progressText: TextView
    private lateinit var titleText: TextView
    private lateinit var content: FrameLayout
    private lateinit var btnBack: Button
    private lateinit var btnNext: Button

    private val answers = mutableMapOf<String, String>()
    private val sections = ChecklistSchema.sections
    private val estimateStep = sections.size
    private var step = 0
    private var saved = false

    private var pendingPhotoField: String? = null
    private var pendingPhotoFile: File? = null

    private var priceAdapter: MeasurementAdapter? = null
    private var totalLabel: TextView? = null
    private var currentTotal = 0.0
    private var estimateReady = false

    private var editingId: Int? = null
    private var editingDate: Long = 0L
    private var restoredEstimate: Map<String, Double>? = null

    private val takePicture = registerForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val fieldId = pendingPhotoField
        val file = pendingPhotoFile
        if (ok && file != null && fieldId != null) {
            val old = answers[fieldId]
            if (!old.isNullOrBlank() && old != file.absolutePath) File(old).delete()
            answers[fieldId] = file.absolutePath
        } else {
            file?.delete()
        }
        pendingPhotoField = null
        pendingPhotoFile = null
        render()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_checklist)
        applySystemBarInsets()

        progressText = findViewById(R.id.tvProgress)
        titleText = findViewById(R.id.tvSectionTitle)
        content = findViewById(R.id.contentContainer)
        btnBack = findViewById(R.id.btnBack)
        btnNext = findViewById(R.id.btnNext)

        btnBack.setOnClickListener {
            if (step > 0) {
                step--
                render()
            }
        }
        btnNext.setOnClickListener { onNext() }

        // Возврат на главный экран: сначала спрашиваем, сохранять ли замер
        findViewById<View>(R.id.btnBackTop).apply {
            setOnClickListener { confirmExit() }
            post { clearFocus() }
        }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                confirmExit()
            }
        })

        val editId = intent.getIntExtra(EXTRA_ID, -1)
        if (editId > 0) {
            editingId = editId
            loadForEdit(editId)
        } else {
            loadDraft()
            render()
        }
    }

    override fun onPause() {
        super.onPause()
        if (!saved) saveDraft()
    }

    private fun onNext() {
        if (step < estimateStep) {
            step++
            render()
        } else {
            saveMeasurement()
        }
    }

    // ---------- Отрисовка ----------

    private fun render() {
        content.removeAllViews()
        val prefix = if (editingId != null) "Редактирование · " else ""
        if (step < estimateStep) {
            val section = sections[step]
            progressText.text = prefix + "Шаг ${step + 1} из ${estimateStep + 1}"
            titleText.text = section.title
            content.addView(buildSectionView(section))
            btnBack.isEnabled = step > 0
            btnNext.text = if (step == estimateStep - 1) "К смете" else "Далее"
        } else {
            progressText.text = prefix + "Шаг ${estimateStep + 1} из ${estimateStep + 1}"
            titleText.text = "Смета по замеру"
            content.addView(buildEstimateView())
            btnBack.isEnabled = true
            btnNext.text = "Сохранить замер"
        }
    }

    private fun buildSectionView(section: ChecklistSection): View {
        val scroll = ScrollView(this)
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(24))
        }
        section.fields.forEach { field ->
            column.addView(buildFieldView(field))
        }
        scroll.addView(column)
        return scroll
    }

    private fun buildFieldView(field: ChecklistField): View {
        val wrapper = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(10), 0, dp(6))
        }

        if (field.type != FieldType.PHOTO) {
            wrapper.addView(TextView(this).apply {
                text = field.label
                textSize = 15f
                setTypeface(typeface, Typeface.BOLD)
            })
        }

        when (field.type) {
            FieldType.TEXT, FieldType.NUMBER, FieldType.DECIMAL -> {
                val edit = EditText(this)
                edit.setText(answers[field.id] ?: "")
                edit.hint = field.unit ?: ""
                edit.inputType = when (field.type) {
                    FieldType.NUMBER -> InputType.TYPE_CLASS_NUMBER
                    FieldType.DECIMAL -> InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
                    else -> InputType.TYPE_CLASS_TEXT
                }
                edit.addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                    override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {
                        answers[field.id] = s?.toString().orEmpty()
                    }
                    override fun afterTextChanged(s: Editable?) {}
                })
                wrapper.addView(edit)
            }

            FieldType.CHOICE -> {
                val value = answers[field.id].orEmpty()
                val view = TextView(this).apply {
                    text = if (value.isBlank()) "Выберите…" else value
                    textSize = 16f
                    setPadding(dp(12), dp(12), dp(12), dp(12))
                    setBackgroundColor(ContextCompat.getColor(this@ChecklistActivity, R.color.bg_alt))
                    isClickable = true
                    isFocusable = true
                    setOnClickListener { showChoice(field, this) }
                }
                wrapper.addView(view)
            }

            FieldType.PHOTO -> {
                wrapper.addView(TextView(this).apply {
                    text = field.label
                    textSize = 15f
                    setTypeface(typeface, Typeface.BOLD)
                })
                wrapper.addView(buildPhotoRow(field))
            }
        }

        field.hint?.let { hint ->
            wrapper.addView(TextView(this).apply {
                text = hint
                textSize = 12f
                alpha = 0.6f
                setPadding(0, dp(4), 0, 0)
            })
        }
        return wrapper
    }

    private fun showChoice(field: ChecklistField, view: TextView) {
        val options = field.options
        val current = options.indexOf(answers[field.id].orEmpty())
        AlertDialog.Builder(this)
            .setTitle(field.label)
            .setSingleChoiceItems(options.toTypedArray(), current) { dialog, which ->
                answers[field.id] = options[which]
                view.text = options[which]
                dialog.dismiss()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun buildPhotoRow(field: ChecklistField): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(4), 0, dp(4))
        }
        val savedPath = answers[field.id]?.takeIf { it.isNotBlank() && File(it).exists() }
        val hasPhoto = savedPath != null

        val thumb = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(72), dp(72))
            scaleType = ImageView.ScaleType.CENTER_CROP
            setBackgroundColor(ContextCompat.getColor(this@ChecklistActivity, R.color.bg_alt))
            if (savedPath != null) {
                loadThumb(savedPath)?.let { setImageBitmap(it) }
                isClickable = true
                isFocusable = true
                contentDescription = "Открыть фото крупнее"
                setOnClickListener { PhotoViewer.show(this@ChecklistActivity, savedPath) }
            }
        }
        row.addView(thumb)

        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, 0, 0)
        }
        column.addView(Button(this).apply {
            text = if (hasPhoto) "Переснять" else "Сделать фото"
            setOnClickListener { startPhotoCapture(field.id) }
        })
        column.addView(TextView(this).apply {
            text = if (hasPhoto) "✓ фото снято" else "фото не сделано"
            textSize = 12f
            alpha = 0.7f
        })
        row.addView(column)
        return row
    }

    private fun loadThumb(path: String): Bitmap? = try {
        val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
        BitmapFactory.decodeFile(path, opts)
    } catch (_: Exception) {
        null
    }

    private fun startPhotoCapture(fieldId: String) {
        val dir = File(filesDir, "photos").apply { mkdirs() }
        val file = File(dir, "${fieldId}_${System.currentTimeMillis()}.jpg")
        pendingPhotoField = fieldId
        pendingPhotoFile = file
        try {
            val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
            takePicture.launch(uri)
        } catch (e: Exception) {
            Toast.makeText(this, "Не удалось открыть камеру: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    // ---------- Смета ----------

    private fun buildEstimateView(): View {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        val total = TextView(this).apply {
            textSize = 24f
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            setTextColor(ContextCompat.getColor(this@ChecklistActivity, R.color.brand))
            setPadding(0, dp(12), 0, dp(8))
            text = "Итого: ${currentTotal.toInt()} ₽"
        }
        totalLabel = total
        root.addView(total)

        root.addView(TextView(this).apply {
            text = "Позиции подставлены из чек-листа. Поправьте количество или добавьте другие работы."
            textSize = 12f
            alpha = 0.6f
            setPadding(dp(16), 0, dp(16), dp(8))
        })

        val recycler = RecyclerView(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
            layoutManager = LinearLayoutManager(this@ChecklistActivity)
        }
        root.addView(recycler)

        root.addView(Button(this).apply {
            text = "Пересчитать из чек-листа"
            setOnClickListener {
                estimateReady = false
                priceAdapter?.preselect(buildAutoEstimate())
                estimateReady = true
            }
        })

        lifecycleScope.launch {
            if (priceAdapter == null) {
                val prices = withContext(Dispatchers.IO) {
                    DatabaseHelper.seedIfEmpty(this@ChecklistActivity)
                    DatabaseHelper.get(this@ChecklistActivity).priceDao().getAll()
                }
                priceAdapter = MeasurementAdapter(prices) { sum ->
                    currentTotal = sum
                    totalLabel?.text = "Итого: ${sum.toInt()} ₽"
                }
            }
            recycler.adapter = priceAdapter
            if (!estimateReady) {
                // при редактировании восстанавливаем смету, сохранённую с замером
                priceAdapter?.preselect(restoredEstimate ?: buildAutoEstimate())
                estimateReady = true
            }
        }
        return root
    }

    /** Правила автоподстановки: ответы чек-листа → позиции прайса. */
    private fun buildAutoEstimate(): Map<String, Double> = EstimateBuilder.build(answers)

    // ---------- Редактирование существующего замера ----------

    /** Загружает сохранённый замер и заполняет им мастер. */
    private fun loadForEdit(id: Int) {
        progressText.text = "Загрузка замера…"
        titleText.text = ""
        lifecycleScope.launch {
            val measurement = withContext(Dispatchers.IO) {
                DatabaseHelper.get(this@ChecklistActivity).measurementDao().getById(id)
            }
            if (measurement == null) {
                Toast.makeText(this@ChecklistActivity, "Замер не найден", Toast.LENGTH_SHORT).show()
                finish()
                return@launch
            }
            editingDate = measurement.date
            parseChecklist(measurement.checklist)
            render()
        }
    }

    /** Разбирает JSON чек-листа обратно в ответы и смету. */
    private fun parseChecklist(json: String) {
        if (json.isBlank()) return
        try {
            val obj = JSONObject(json)
            obj.keys().forEach { key ->
                if (key == KEY_ESTIMATE) {
                    val estimate = obj.optJSONObject(key)
                    if (estimate != null) {
                        val map = mutableMapOf<String, Double>()
                        estimate.keys().forEach { name ->
                            map[name] = estimate.optDouble(name, 0.0)
                        }
                        restoredEstimate = map
                    }
                } else if (!key.startsWith("__")) {
                    answers[key] = obj.optString(key, "")
                }
            }
        } catch (_: Exception) {
            // повреждённый JSON — откроем пустой чек-лист
        }
    }

    // ---------- Выход ----------

    /** Выход с экрана замера: спрашиваем, сохранять ли введённые данные. */
    private fun confirmExit() {
        AlertDialog.Builder(this)
            .setTitle("Сохранить замер?")
            .setMessage("Если выйти без сохранения, введённые данные будут потеряны.")
            .setPositiveButton("Сохранить") { _, _ -> saveMeasurement() }
            .setNeutralButton("Не сохранять") { _, _ ->
                saved = true
                clearDraft()
                finish()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    // ---------- Сохранение ----------

    private fun saveMeasurement() {
        val clientName = answers["client_name"].orEmpty().trim()
        if (clientName.isEmpty()) {
            Toast.makeText(this, "Укажите имя клиента (раздел 1)", Toast.LENGTH_LONG).show()
            step = 0
            render()
            return
        }

        val adapter = priceAdapter
        if (adapter == null || currentTotal <= 0) {
            Toast.makeText(this, "Смета пуста — проверьте количество работ", Toast.LENGTH_LONG).show()
            return
        }

        // смету сохраняем вместе с чек-листом, чтобы при правке восстановить её как была
        val estimateJson = JSONObject().apply {
            adapter.getSelectedItems().forEach { sel -> put(sel.item.name, sel.quantity) }
        }
        val json = JSONObject().apply {
            answers.forEach { (k, v) -> if (!k.startsWith("__")) put(k, v) }
            put(KEY_ESTIMATE, estimateJson)
        }.toString()

        val details = adapter.getSelectedItems().joinToString("\n") { sel ->
            val qty = if (sel.item.isPerMeter) {
                "${formatQty(sel.quantity)} м"
            } else {
                "×${formatQty(sel.quantity)}"
            }
            "${sel.item.name} $qty — ${(sel.item.price * sel.quantity).toInt()} ₽"
        }

        val currentId = editingId
        val measurement = Measurement(
            id = currentId ?: 0,
            // при правке сохраняем исходную дату замера
            date = if (currentId != null) editingDate else System.currentTimeMillis(),
            totalSum = currentTotal.toInt(),
            details = details,
            clientName = clientName,
            address = answers["address"].orEmpty().trim(),
            checklist = json
        )

        saved = true
        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                val dao = DatabaseHelper.get(this@ChecklistActivity).measurementDao()
                if (currentId != null) dao.update(measurement) else dao.insert(measurement)
            }
            clearDraft()
            val message = if (currentId != null) "Замер обновлён" else "Замер сохранён"
            Toast.makeText(this@ChecklistActivity, message, Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    private fun formatQty(value: Double): String =
        if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()

    // ---------- Черновик ----------

    private fun draftPrefs() = getSharedPreferences("checklist_draft", MODE_PRIVATE)

    private fun saveDraft() {
        val json = JSONObject().apply { answers.forEach { (k, v) -> put(k, v) } }
        draftPrefs().edit().putString("answers", json.toString()).apply()
    }

    private fun loadDraft() {
        val raw = draftPrefs().getString("answers", null) ?: return
        try {
            val obj = JSONObject(raw)
            obj.keys().forEach { key ->
                if (!key.startsWith("__")) answers[key] = obj.optString(key, "")
            }
        } catch (_: Exception) {
            // повреждённый черновик игнорируем
        }
    }

    private fun clearDraft() {
        draftPrefs().edit().clear().apply()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
