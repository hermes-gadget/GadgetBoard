// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.tools

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.MotionEvent
import android.view.View
import helium314.keyboard.latin.R
import helium314.keyboard.latin.tools.InkRecognizer.Point

/** Strokes stay in this view and are discarded after each choice or on leaving the keyboard. */
@SuppressLint("ClickableViewAccessibility") // A drawing surface. Choices and editing actions are separate controls.
internal class InkPad(context: Context) : View(context) {
    var choices: (List<Char>) -> Unit = {}
    var inkColor: Int
        get() = pen.color
        set(value) {
            pen.color = value
            caption.color = value
            invalidate()
        }

    private val strokes = mutableListOf<MutableList<Point>>()
    private val path = Path()
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeWidth = resources.displayMetrics.density * 3
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private var drawing = false
    private val hint = context.getString(R.string.typing_ink_help)
    private val caption = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 16f * resources.displayMetrics.density
    }

    init { contentDescription = hint }

    override fun onDraw(canvas: Canvas) {
        if (strokes.isEmpty()) {
            caption.textSize = minOf(16f * resources.displayMetrics.density,
                (width - 20f) / caption.measureText(hint).coerceAtLeast(1f) * caption.textSize).coerceAtLeast(1f)
            canvas.drawText(hint, width / 2f, (height - caption.ascent() - caption.descent()) / 2f, caption)
        } else canvas.drawPath(path, pen)
    }

    fun clear() {
        drawing = false
        path.reset()
        strokes.clear()
        invalidate()
        choices(emptyList())
    }

    private fun add(x: Float, y: Float) {
        val stroke = strokes.last()
        if (stroke.size >= 320) return
        val point = Point(x.coerceIn(0f, width.toFloat()), y.coerceIn(0f, height.toFloat()))
        if (stroke.isEmpty()) path.moveTo(point.x, point.y)
        else path.lineTo(point.x, point.y)
        stroke.add(point)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (strokes.size >= 12) clear()
                strokes.add(mutableListOf())
                drawing = true
                add(event.x, event.y)
            }
            MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP -> if (drawing) {
                for (i in 0 until event.historySize) add(event.getHistoricalX(i), event.getHistoricalY(i))
                add(event.x, event.y)
                if (event.actionMasked == MotionEvent.ACTION_UP) {
                    drawing = false
                    choices(InkRecognizer.recognise(strokes))
                }
            }
            MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_DOWN -> clear()
        }
        invalidate()
        return true
    }
}
