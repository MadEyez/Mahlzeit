package org.mensaplan.app

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.*
import org.junit.Test

class AccountAccentTest {
    @Test fun orderSwitchesAndFreeSlotsKeepExistingAssignments() {
        val first = assignAccents(linkedSetOf("c", "a", "b"), emptyMap<String, String>())
        assertEquals(AccountAccent.entries, first.values.toList())
        val saved = first.mapValues { it.value.name }
        assertEquals(first, assignAccents(linkedSetOf("a", "b", "c"), saved))
        val next = assignAccents(linkedSetOf("d", "b", "c"), saved)
        assertEquals(first["c"], next["c"])
        assertEquals(first["b"], next["b"])
        assertEquals(first["a"], next["d"])
        val fourth = assignAccents(first.keys + "d", saved)
        assertEquals(4, fourth.size)
        assertEquals(first, fourth - "d")
        assertEquals(AccountAccent.DENIM, fourth["d"])
    }

    @Test fun initialsHandleWhitespaceAndSupplementaryCharacters() {
        assertEquals("Ö", accountInitial("  özlem"))
        assertEquals("🌱", accountInitial("🌱 Test"))
    }

    @Test fun textAndRatingContrastAcrossAccountsAndThemes() {
        fun verify(a: Color, b: Color, min: Float = 4.5f) {
            val x = a.luminance()
            val y = b.luminance()
            val contrast = (maxOf(x, y) + .05f) / (minOf(x, y) + .05f)
            assertTrue("$a on $b: $contrast", contrast >= min)
        }
        for (dark in listOf(false, true)) for (account in AccountAccent.entries) {
            val scheme = Mahlzeit.scheme(account, dark)
            val today = account.colors(dark).today
            verify(Color.White, today)
            verify(scheme.primary, scheme.surface)
            verify(scheme.primary, scheme.background)
            verify(scheme.onPrimary, scheme.primary)
            verify(scheme.onPrimaryContainer, scheme.primaryContainer)
            verify(scheme.tertiary, scheme.surface)
            verify(Mahlzeit.warningText(dark), scheme.surface)
            verify(Mahlzeit.onBooked, Mahlzeit.bookedBg(dark))
            verify(Mahlzeit.onOrange, Mahlzeit.accentOrange(dark))
            for (rating in listOf("", "+", "-")) {
                verify(Mahlzeit.ratingTint(rating, dark, true), today, 3f)
                verify(Mahlzeit.ratingTint(rating, dark, false), scheme.surface, 3f)
            }
        }
    }
}
