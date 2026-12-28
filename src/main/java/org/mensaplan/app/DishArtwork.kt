package org.mensaplan.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.graphics.createBitmap

// A software canvas lets the shadow follow the illustration's alpha, including in RemoteViews.
internal fun Context.dishArtwork(drawable: Int, pixels: Int, badge: Color? = null): Bitmap {
    val size = pixels.coerceIn(32, 320)
    val pad = (size * .075f).toInt()
    val dish = createBitmap(size, size)
    requireNotNull(getDrawable(drawable)).apply {
        setBounds(pad, pad, size - pad, size - pad)
        draw(Canvas(dish))
    }
    val result = createBitmap(size, size)
    val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xB8132034.toInt()
        maskFilter = BlurMaskFilter(size * .048f, BlurMaskFilter.Blur.NORMAL)
    }
    Canvas(result).apply {
        if (badge != null) {
            fillShape(todayBadge, badge)
        }
        drawBitmap(dish.extractAlpha(), 0f, size * .036f, shadow)
        drawBitmap(dish, 0f, 0f, null)
    }
    return result
}

// RemoteViews uses the same outlines as the Compose plan, including the asymmetric leaf.
private fun Canvas.fillShape(shape: Shape, color: Color) {
    val outline = shape.createOutline(Size(width.toFloat(), height.toFloat()), LayoutDirection.Ltr, Density(1f))
    androidx.compose.ui.graphics.Canvas(this).drawOutline(outline, androidx.compose.ui.graphics.Paint().apply {
        this.color = color
    })
}

internal fun widgetInitial(name: String, accent: AccountAccent, dark: Boolean, size: Int): Bitmap {
    val image = createBitmap(size, size)
    val colors = accent.colors(dark)
    val canvas = Canvas(image)
    canvas.fillShape(accent.shape, colors.container)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = colors.onContainer.toArgb()
        textSize = size * .54f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)
    }
    canvas.drawText(accountInitial(name), size / 2f, (size - paint.ascent() - paint.descent()) / 2, paint)
    return image
}
