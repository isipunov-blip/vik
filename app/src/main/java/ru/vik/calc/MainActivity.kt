package ru.vik.calc

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        applySystemBarInsets()

        // Предзаполняем прайс базовыми позициями в фоне (без блокировки UI)
        lifecycleScope.launch(Dispatchers.IO) {
            DatabaseHelper.seedIfEmpty(this@MainActivity)
        }

        // Кнопка «Справочник цен»
        findViewById<Button>(R.id.btnOpenPriceList).setOnClickListener {
            startActivity(Intent(this, PriceListActivity::class.java))
        }

        // Кнопка «Новый замер» — чек-лист с 9 разделами
        findViewById<Button>(R.id.btnOpenNewMeasurement).setOnClickListener {
            startActivity(Intent(this, ChecklistActivity::class.java))
        }

        // Кнопка «История замеров»
        findViewById<Button>(R.id.btnHistory).setOnClickListener {
            startActivity(Intent(this, HistoryActivity::class.java))
        }

        // Кнопка «Памятка замерщику»
        findViewById<Button>(R.id.btnTips).setOnClickListener {
            startActivity(Intent(this, TipsActivity::class.java))
        }

        // Шестерёнка — настройки (тема и контакты)
        findViewById<android.widget.ImageButton>(R.id.btnSettings).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
    }
}
