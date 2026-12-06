package ru.vik.calc

import android.app.Dialog
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import java.io.File

/**
 * Полноэкранный просмотр фотографии замера.
 * Открывается по нажатию на миниатюру: фото растягивается на весь экран,
 * поддерживает увеличение двумя пальцами, двойное касание и перетаскивание.
 */
object PhotoViewer {

    fun show(context: Context, path: String) {
        if (path.isBlank() || !File(path).exists()) {
            Toast.makeText(context, "Фото не найдено", Toast.LENGTH_SHORT).show()
            return
        }

        val dialog = Dialog(context, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.BLACK))

        val root = FrameLayout(context).apply { setBackgroundColor(Color.BLACK) }

        val image = ImageView(context).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = ImageView.ScaleType.FIT_CENTER
            setImageBitmap(decodeForScreen(context, path))
        }
        root.addView(image)

        val zoom = ZoomTouch(image)
        image.setOnTouchListener(zoom)
        image.contentDescription = "Фотография замера"

        val hint = TextView(context).apply {
            text = "Два пальца — увеличить, двойное касание — приблизить"
            setTextColor(Color.argb(160, 255, 255, 255))
            textSize = 12f
            gravity = Gravity.CENTER
            setPadding(24, 16, 24, 32)
        }
        root.addView(
            hint,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM
            )
        )

        val close = TextView(context).apply {
            text = "✕"
            setTextColor(Color.WHITE)
            textSize = 24f
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 0)
            setOnClickListener { dialog.dismiss() }
        }
        root.addView(
            close,
            FrameLayout.LayoutParams(dp(context, 56), dp(context, 56), Gravity.TOP or Gravity.END)
        )

        dialog.setContentView(root)
        dialog.show()
        zoom.reset()
    }

    private fun dp(context: Context, value: Int): Int =
        (value * context.resources.displayMetrics.density).toInt()

    /** Декодирует фото с уменьшением, чтобы не занять всю память. */
    private fun decodeForScreen(context: Context, path: String): Bitmap? = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)

        val target = (context.resources.displayMetrics.widthPixels)
            .coerceAtLeast(1080)
        var sample = 1
        while (bounds.outWidth / sample > target * 2) {
            sample *= 2
        }
        BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
    } catch (_: Exception) {
        null
    }

    /** Жесты: увеличение щипком, перетаскивание, двойное касание. */
    private class ZoomTouch(private val view: ImageView) : View.OnTouchListener {

        private var scale = 1f
        private var lastX = 0f
        private var lastY = 0f

        private val scaleDetector = ScaleGestureDetector(
            view.context,
            object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                override fun onScale(detector: ScaleGestureDetector): Boolean {
                    scale = (scale * detector.scaleFactor).coerceIn(1f, 6f)
                    applyScale()
                    return true
                }
            }
        )

        private val tapDetector = GestureDetector(
            view.context,
            object : GestureDetector.SimpleOnGestureListener() {
                override fun onDoubleTap(e: MotionEvent): Boolean {
                    scale = if (scale > 1.5f) 1f else 2.5f
                    applyScale()
                    return true
                }
            }
        )

        private fun applyScale() {
            view.scaleX = scale
            view.scaleY = scale
            if (scale <= 1f) {
                view.translationX = 0f
                view.translationY = 0f
            }
        }

        fun reset() {
            scale = 1f
            view.translationX = 0f
            view.translationY = 0f
            applyScale()
        }

        override fun onTouch(v: View, event: MotionEvent): Boolean {
            scaleDetector.onTouchEvent(event)
            tapDetector.onTouchEvent(event)

            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                    lastX = event.x
                    lastY = event.y
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!scaleDetector.isInProgress && scale > 1f) {
                        v.translationX += event.x - lastX
                        v.translationY += event.y - lastY
                        lastX = event.x
                        lastY = event.y
                    }
                }
            }
            return true
        }
    }
}
