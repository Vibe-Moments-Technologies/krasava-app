package com.jetbrains.kmpapp.data.model

/** Fractions of the space the button can travel, excluding the header and dock. */
internal data class QrButtonPosition(val x: Float = 1f, val y: Float = 1f) {
    fun move(dx: Float, dy: Float, width: Int, height: Int) = QrButtonPosition(
        if (width > 0) (x + dx / width).coerceIn(0f, 1f) else x,
        if (height > 0) (y + dy / height).coerceIn(0f, 1f) else y
    )

    fun encode() = "$x,$y"

    companion object {
        fun restore(raw: String?): QrButtonPosition {
            val parts = raw?.split(',', limit = 2) ?: return QrButtonPosition()
            val x = parts[0].toFloatOrNull() ?: return QrButtonPosition()
            val y = parts.getOrNull(1)?.toFloatOrNull() ?: return QrButtonPosition()
            return if (x in 0f..1f && y in 0f..1f) QrButtonPosition(x, y) else QrButtonPosition()
        }
    }
}
