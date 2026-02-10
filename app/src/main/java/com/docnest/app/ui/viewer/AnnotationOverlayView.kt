package com.docnest.app.ui.viewer

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View

class AnnotationOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    enum class Mode { NONE, PEN, HIGHLIGHT, TEXT }

    data class Stroke(
        val path: Path,
        val color: Int,
        val width: Float,
        val alpha: Int
    )

    data class TextNote(
        val xRatio: Float,
        val yRatio: Float,
        val text: String,
        val color: Int
    )

    var mode: Mode = Mode.NONE
    var penColor: Int = Color.parseColor("#DC2626")
    var onTextTapListener: ((xRatio: Float, yRatio: Float) -> Unit)? = null

    private val pageStrokes = mutableMapOf<Int, MutableList<Stroke>>()
    private val pageNotes = mutableMapOf<Int, MutableList<TextNote>>()
    private var currentPage = 0
    private var activePath: Path? = null

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 36f
        typeface = Typeface.DEFAULT_BOLD
    }

    fun setPage(pageIndex: Int) {
        currentPage = pageIndex
        invalidate()
    }

    fun addTextNote(xRatio: Float, yRatio: Float, text: String) {
        val notes = pageNotes.getOrPut(currentPage) { mutableListOf() }
        notes.add(TextNote(xRatio, yRatio, text, penColor))
        invalidate()
    }

    fun undo() {
        val strokes = pageStrokes[currentPage]
        if (!strokes.isNullOrEmpty()) {
            strokes.removeAt(strokes.lastIndex)
            invalidate()
            return
        }
        val notes = pageNotes[currentPage]
        if (!notes.isNullOrEmpty()) {
            notes.removeAt(notes.lastIndex)
            invalidate()
        }
    }

    fun clearPage() {
        pageStrokes[currentPage]?.clear()
        pageNotes[currentPage]?.clear()
        invalidate()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (mode == Mode.NONE) return false

        if (mode == Mode.TEXT) {
            if (event.action == MotionEvent.ACTION_UP && width > 0 && height > 0) {
                onTextTapListener?.invoke(event.x / width, event.y / height)
            }
            return true
        }

        val x = event.x
        val y = event.y
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                val path = Path().apply { moveTo(x, y) }
                activePath = path
                val stroke = if (mode == Mode.HIGHLIGHT) {
                    Stroke(path, Color.YELLOW, 28f, 110)
                } else {
                    Stroke(path, penColor, 7f, 255)
                }
                pageStrokes.getOrPut(currentPage) { mutableListOf() }.add(stroke)
                invalidate()
            }
            MotionEvent.ACTION_MOVE -> {
                activePath?.lineTo(x, y)
                invalidate()
            }
            MotionEvent.ACTION_UP -> {
                activePath = null
            }
        }
        return true
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        drawPageAnnotations(canvas, currentPage, width.toFloat(), height.toFloat())
    }

    fun drawPageAnnotations(canvas: Canvas, pageIndex: Int, targetW: Float, targetH: Float) {
        val scaleX = if (width > 0) targetW / width.toFloat() else 1f
        val scaleY = if (height > 0) targetH / height.toFloat() else 1f
        val matrix = Matrix().apply { setScale(scaleX, scaleY) }

        pageStrokes[pageIndex]?.forEach { stroke ->
            paint.color = stroke.color
            paint.alpha = stroke.alpha
            paint.strokeWidth = stroke.width * scaleX
            val transformed = Path(stroke.path)
            transformed.transform(matrix)
            canvas.drawPath(transformed, paint)
        }

        pageNotes[pageIndex]?.forEach { note ->
            textPaint.color = note.color
            textPaint.textSize = 36f * scaleX
            canvas.drawText(note.text, note.xRatio * targetW, note.yRatio * targetH, textPaint)
        }
    }
}
