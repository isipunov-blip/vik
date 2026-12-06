package ru.vik.calc

import android.os.Bundle
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

/** Памятка замерщику — 7 главных правил (второй лист Excel). */
class TipsActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_tips)
        applySystemBarInsets()

        findViewById<android.view.View>(R.id.btnBackTop).apply {
            setOnClickListener { finish() }
            post { clearFocus() }
        }

        val container = findViewById<LinearLayout>(R.id.tipsContainer)
        ChecklistSchema.tips.forEachIndexed { index, tip ->
            container.addView(TextView(this).apply {
                text = "${index + 1}. $tip"
                textSize = 16f
                setLineSpacing(0f, 1.3f)
                setPadding(0, dp(8), 0, dp(8))
            })
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
