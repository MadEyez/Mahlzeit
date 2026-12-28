package org.mensaplan.app

import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Test

class PlanLayoutTest {
    @Test fun planWeightsKeepTheReadingOrder() {
        val plan = PlanLayout(360.dp, 760.dp, 1f)
        for (style in listOf(plan.title, plan.todayMeal, plan.date)) assertEquals(FontWeight.Black, style.fontWeight)
        for (style in listOf(plan.weekday, plan.meal)) assertEquals(FontWeight.ExtraBold, style.fontWeight)
        assertEquals(FontWeight.Bold, plan.label.fontWeight)
        assertEquals(FontWeight.Normal, plan.side.fontWeight)
    }

    @Test fun phoneProportionsAndTouchTargets() {
        val plan = PlanLayout(360.dp, 760.dp, 1f)
        assertEquals(34.56f, plan.title.fontSize.value, .01f)
        assertEquals(27.72f, plan.todayMeal.fontSize.value, .01f)
        assertEquals(122.4f, plan.todayImage.value, .01f)
        assertEquals(68.4f, plan.image.value, .01f)
        assertFalse(plan.stackMeal)
        assertFalse(plan.scrollHeader)
        val narrow = PlanLayout(320.dp, 640.dp, 1f)
        assertTrue(narrow.avatar >= 48.dp && narrow.image >= 48.dp)
        assertTrue(narrow.todayMeal.fontSize.isSp)
        assertEquals(PlanLayout(400.dp, 800.dp, 1f).image, PlanLayout(800.dp, 400.dp, 1f).image)
    }

    @Test fun largeTypeReflowsWithoutShrinkingDishNames() {
        val regular = PlanLayout(320.dp, 640.dp, 1f)
        val enlarged = PlanLayout(320.dp, 640.dp, 1.5f)
        assertFalse(regular.stackMeal)
        assertTrue(enlarged.stackMeal)
        assertTrue(enlarged.scrollHeader)
        assertEquals(regular.todayMeal.fontSize, enlarged.todayMeal.fontSize)
        assertEquals(regular.meal.fontSize, enlarged.meal.fontSize)
        assertTrue(PlanLayout(640.dp, 320.dp, 1f).scrollHeader)
    }
}
