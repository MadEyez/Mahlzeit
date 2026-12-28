package org.mensaplan.app

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import kotlin.math.cos
import kotlin.math.sin

internal data class AccentColors(
    val primary: Color, val container: Color, val onContainer: Color,
    val onPrimary: Color = Color.White, val today: Color = primary
)

internal enum class AccountAccent(val shape: Shape, private val light: AccentColors, private val dark: AccentColors) {
    DENIM(CircleShape,
        AccentColors(Color(0xFF304FAD), Color(0xFFDCE5FF), Color(0xFF102961)),
        AccentColors(Color(0xFFADC5FF), Color(0xFF263F73), Color(0xFFDBE6FF), Color(0xFF102B53), Color(0xFF253F8A))),
    PETROL(RoundedCornerShape(26),
        AccentColors(Color(0xFF00616B), Color(0xFFABEDEB), Color(0xFF00373D)),
        AccentColors(Color(0xFF74D6DA), Color(0xFF00464E), Color(0xFFAAEFF0), Color(0xFF003337), Color(0xFF00505B))),
    PLUM(RoundedCornerShape(50, 15, 50, 15),
        AccentColors(Color(0xFF843671), Color(0xFFFFD7EF), Color(0xFF521043)),
        AccentColors(Color(0xFFF6ADE0), Color(0xFF5A224E), Color(0xFFFFD7EF), Color(0xFF4C103F), Color(0xFF6D285E)));

    fun colors(night: Boolean) = if (night) dark else light
}

internal val LocalDark = staticCompositionLocalOf { false }

@Composable
internal fun MahlzeitTheme(dark: Boolean, accent: AccountAccent, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalDark provides dark) {
        MaterialTheme(colorScheme = Mahlzeit.scheme(accent, dark), content = content)
    }
}

internal object Mahlzeit {
    val orange = Color(0xFFFF9F43)
    val onOrange = Color(0xFF2B1700)
    val booked = Color(0xFFB8F05A)
    val onBooked = Color(0xFF17240A)
    private val dishes = listOf(Color(0xFFFFD3CB), Color(0xFFC1E8FF), Color(0xFFFFE1BF))
    private val dishesDark = listOf(Color(0xFF81463E), Color(0xFF295C78), Color(0xFF79502C))
    fun rosette(dark: Boolean) = if (dark) Color(0xFFF3B96B) else Color(0xFFFFD294)
    fun warningText(dark: Boolean) = if (dark) Color(0xFFFFCE89) else Color(0xFF904500)
    fun accentOrange(dark: Boolean) = if (dark) Color(0xFFE58C38) else orange
    fun bookedBg(dark: Boolean) = if (dark) Color(0xFFA6DC4C) else booked
    fun dishColor(index: Int, dark: Boolean) = (if (dark) dishesDark else dishes).let { it[index.mod(it.size)] }
    fun ratingTint(rating: String, dark: Boolean, todayCard: Boolean) = when (rating) {
        "+" -> when {
            todayCard -> Color(0xFFFF8DA1)
            dark -> Color(0xFFFF6B81)
            else -> Color(0xFFD41E47)
        }
        "-" -> when {
            todayCard -> Color(0xFFCBB8F7)
            dark -> Color(0xFFB79EE8)
            else -> Color(0xFF7454A6)
        }
        else -> when {
            todayCard -> Color(0xFFD8E4FF)
            dark -> Color(0xFF93A6BC)
            else -> Color(0xFF607285)
        }
    }
    private val ink = Color(0xFF15202B)
    private val snow = Color(0xFFE8EEF5)
    private val schemes = AccountAccent.entries.associateWith { light(it.colors(false)) to dark(it.colors(true)) }
    fun scheme(accent: AccountAccent, dark: Boolean) = schemes.getValue(accent).let { if (dark) it.second else it.first }

    private fun light(accent: AccentColors) = lightColorScheme(
        primary = accent.primary, onPrimary = accent.onPrimary, surfaceTint = accent.primary,
        primaryContainer = accent.container, onPrimaryContainer = accent.onContainer,
        secondary = Color(0xFF475B78), onSecondary = Color.White,
        secondaryContainer = Color(0xFFE0E7FF), onSecondaryContainer = ink,
        tertiary = Color(0xFF086347), onTertiary = Color.White,
        tertiaryContainer = Color(0xFFC8F3E1), onTertiaryContainer = Color(0xFF043B2A),
        background = Color(0xFFF2F6FC), onBackground = ink,
        surface = Color.White, onSurface = ink,
        surfaceVariant = Color(0xFFE6EEF8), onSurfaceVariant = Color(0xFF4B5C70),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color(0xFFF6F9FE),
        surfaceContainer = Color(0xFFEDF3FB),
        surfaceContainerHigh = Color(0xFFE8F0FA),
        surfaceContainerHighest = Color(0xFFDCE6F4),
        outline = Color(0xFF6B7C93), outlineVariant = Color(0xFFD2DCEB),
        error = Color(0xFFC62839), onError = Color.White,
        errorContainer = Color(0xFFFFDAD9), onErrorContainer = Color(0xFF5C0A15)
    )
    private fun dark(accent: AccentColors) = darkColorScheme(
        primary = accent.primary, onPrimary = accent.onPrimary, surfaceTint = accent.primary,
        primaryContainer = accent.container, onPrimaryContainer = accent.onContainer,
        secondary = Color(0xFFADC2DD), onSecondary = Color(0xFF17273C),
        secondaryContainer = Color(0xFF243863), onSecondaryContainer = snow,
        tertiary = Color(0xFF85DCB9), onTertiary = Color(0xFF043B2A),
        tertiaryContainer = Color(0xFF0E4D38), onTertiaryContainer = Color(0xFFC8F3E1),
        background = Color(0xFF0F1722), onBackground = snow,
        surface = Color(0xFF1B2736), onSurface = snow,
        surfaceVariant = Color(0xFF233245), onSurfaceVariant = Color(0xFFA7B8CC),
        surfaceContainerLowest = Color(0xFF0B121B),
        surfaceContainerLow = Color(0xFF141E2B),
        surfaceContainer = Color(0xFF1B2736),
        surfaceContainerHigh = Color(0xFF223044),
        surfaceContainerHighest = Color(0xFF2B3B52),
        outline = Color(0xFF7D90A8), outlineVariant = Color(0xFF2E3F55),
        error = Color(0xFFFF8A8A), onError = Color(0xFF5C0A15),
        errorContainer = Color(0xFF7A1724), onErrorContainer = Color(0xFFFFDAD9)
    )
}

// Match the twelve shallow, rounded waves of the account preview at any size.
internal val todayBadge = GenericShape { size, _ ->
    val radius = size.minDimension / 2
    val inner = radius * .912f
    val step = Math.PI.toFloat() / 12
    moveTo(radius, 0f)
    repeat(24) {
        val a = it * step
        val b = a + step
        val start = if (it % 2 == 0) radius else inner
        val end = if (it % 2 == 0) inner else radius
        val handle = radius * step / 3
        cubicTo(
            radius + start * sin(a) + handle * cos(a), radius - start * cos(a) + handle * sin(a),
            radius + end * sin(b) - handle * cos(b), radius - end * cos(b) - handle * sin(b),
            radius + end * sin(b), radius - end * cos(b)
        )
    }
    close()
}
