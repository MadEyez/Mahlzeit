package org.mensaplan.app

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

internal val planFont = FontFamily.SansSerif

// Scale the phone design within a bounded range. All type still uses Android's
// font scale, and touch targets are independent of the visible artwork.
@Immutable
internal class PlanLayout(width: Dp, height: Dp, fontScale: Float) {
    val compactHeader = width / fontScale < 350.dp
    val scrollHeader = height < 420.dp || fontScale >= 1.5f
    val stackMeal = width / fontScale < 300.dp
    val stackControls = width / fontScale < 260.dp

    private val base = width.coerceIn(320.dp, 400.dp)
    val margin = base * .035f
    val headerInset = base * .015f
    val avatar = (base * .136f).coerceAtLeast(48.dp)
    val inset = base * .055f
    val largeCorner = base * .125f
    val smallCorner = base * .045f
    val cardGap = base * .027f
    val rowGap = base * .03f
    val actionGap = base * .04f
    val image = base * .19f
    val todayImage = base * .34f
    val heart = base * .053f
    val todayHeart = base * .063f
    val labelGap = base * .016f
    val pillPadding = base * .04f
    val pillVertical = base * .029f

    private fun type(fraction: Float, minimum: Float, leading: Float, weight: FontWeight) =
        TextStyle(fontFamily = planFont, fontSize = (base.value * fraction).coerceAtLeast(minimum).sp,
            lineHeight = leading.em, fontWeight = weight, letterSpacing = 0.sp)

    val title = type(.096f, 30f, 1.1f, FontWeight.Black)
    val todayMeal = type(.077f, 24f, 1.09f, FontWeight.Black).copy(hyphens = Hyphens.Auto)
    val date = type(.11f, 35f, 1.05f, FontWeight.Black)
    val weekday = type(.053f, 17f, 1.2f, FontWeight.ExtraBold)
    val meal = type(.049f, 16f, 1.2f, FontWeight.ExtraBold).copy(hyphens = Hyphens.Auto)
    val side = type(.039f, 14f, 1.2f, FontWeight.Normal)
    val label = side.copy(fontWeight = FontWeight.Bold)
}
