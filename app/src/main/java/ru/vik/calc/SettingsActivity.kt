package ru.vik.calc

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.RadioGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

/** Настройки: тема оформления и контакты автора. */
class SettingsActivity : AppCompatActivity() {

    companion object {
        private const val CONTACT_EMAIL = "iysipunov@yandex.ru"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        applySystemBarInsets()

        findViewById<android.view.View>(R.id.btnBackTop).apply {
            setOnClickListener { finish() }
            post { clearFocus() }
        }

        setupTheme()
        setupContacts()
        setupAbout()
    }

    private fun setupTheme() {
        val group = findViewById<RadioGroup>(R.id.rgTheme)

        // сначала выставляем текущий выбор, потом вешаем слушатель,
        // чтобы программная установка не переключала тему
        when (ThemePrefs.getMode(this)) {
            ThemePrefs.MODE_LIGHT -> group.check(R.id.rbLight)
            ThemePrefs.MODE_DARK -> group.check(R.id.rbDark)
            else -> group.check(R.id.rbSystem)
        }

        group.setOnCheckedChangeListener { _, checkedId ->
            val mode = when (checkedId) {
                R.id.rbLight -> ThemePrefs.MODE_LIGHT
                R.id.rbDark -> ThemePrefs.MODE_DARK
                else -> ThemePrefs.MODE_SYSTEM
            }
            ThemePrefs.setMode(this, mode)
        }
    }

    private fun setupContacts() {
        findViewById<TextView>(R.id.tvEmail).setOnClickListener {
            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$CONTACT_EMAIL"))
            try {
                startActivity(intent)
            } catch (_: Exception) {
                // почтового клиента нет — просто показываем адрес в буфере не нужно,
                // оставляем как есть
            }
        }
    }

    private fun setupAbout() {
        val version = try {
            packageManager.getPackageInfo(packageName, 0).versionName
        } catch (_: Exception) {
            null
        }
        findViewById<TextView>(R.id.tvAbout).text = buildString {
            append("Вик — калькулятор монтажа кондиционеров")
            if (!version.isNullOrBlank()) {
                append("\nВерсия ").append(version)
            }
        }
    }
}
