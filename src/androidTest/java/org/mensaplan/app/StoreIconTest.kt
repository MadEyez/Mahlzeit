package org.mensaplan.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Test
import java.io.File

class StoreIconTest {
    @Test fun allDishAndMenuIconsRenderWithTransparentMargins() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val resources = illustrations.values.map { it.first } + MenuLabel.entries.map { it.drawable }
        check(resources.distinct().size == resources.size)
        for (resource in resources) {
            val image = context.dishArtwork(resource, 64)
            val name = context.resources.getResourceName(resource)
            for (x in listOf(0, 63)) for (y in listOf(0, 63)) {
                check(Color.alpha(image.getPixel(x, y)) == 0) { name }
            }
            check((12..52 step 4).any { x -> Color.alpha(image.getPixel(x, 32)) > 128 }) { name }
        }
    }

    @Test fun launcherIconLoadsAsAdaptiveIcon() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        check(context.getDrawable(context.applicationInfo.icon) is AdaptiveIconDrawable)
    }

    @Test fun renderLauncherPreview() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val bitmap = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(context.getColor(R.color.launcher_background))
        requireNotNull(context.getDrawable(R.drawable.lunch)).apply {
            setBounds(-163, -163, 675, 675)
            draw(canvas)
        }
        File(context.cacheDir, "launcher-preview.png").outputStream().use {
            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
    }
}
