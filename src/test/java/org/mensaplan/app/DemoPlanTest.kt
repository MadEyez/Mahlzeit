package org.mensaplan.app

import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class DemoPlanTest {
    private val demo = DemoPlan(DemoAccount.MIA)
    private val parent = PlanAccess(false)
    private val start = DemoPlan.currentStart
    private val original = requireNotNull(demo.week(start))

    @Test fun importCanPauseResumeAndNeverWritesToAnotherDemoAccount() = runBlocking {
        val first = DemoPlan.importStart
        val second = first.plusWeeks(1)
        val ben = DemoPlan(DemoAccount.BEN)
        val steps = mutableListOf<Int>()
        suspend fun load() = demo.importExamples(first, { steps.size == 1 }) { done, total ->
            assertEquals(2, total)
            steps.add(done)
        }
        assertEquals(1, load())
        assertNull(demo.week(first))
        assertNotNull(demo.week(second))
        steps.clear()
        assertEquals(1, load())
        assertEquals(listOf(2), steps)
        assertEquals(0, demo.importExamples(first, { false }) { _, _ -> fail() })
        assertEquals(6, demo.dates.size)
        assertNull(ben.week(second))
        assertEquals(1, ben.importExamples(second, { false }) { _, _ -> })
        assertNull(ben.week(first))
        assertNull(DemoPlan(DemoAccount.MIA).week(first))
        for (date in listOf(first, second)) {
            val imported = requireNotNull(demo.week(date))
            assertNull(imported.balance)
            assertTrue(imported.meals.any { it.delivered })
            assertTrue(imported.meals.all { !it.open && demo.submit(imported, it, parent) == null })
        }
        assertEquals(original.balance, demo.week(start)?.balance)
    }

    @Test fun orderChangeCancelAndResetAcrossWeeks() {
        val day = start.plusDays(3).toString()
        val (first, second) = original.day(day)
        assertEquals(BookingAction.ORDER, demo.action(original, first, parent))
        val ordered = requireNotNull(demo.submit(original, first, parent))
        assertEquals("24,50 €", original.balance)
        assertEquals("20,60 €", ordered.balance)
        assertEquals(listOf(1, 0), ordered.day(day).map { it.quantity })
        assertNull(demo.submit(original, first, parent))
        assertEquals(BookingAction.CHANGE, demo.action(ordered, second, parent))
        val changed = requireNotNull(demo.submit(ordered, second, parent))
        assertEquals("20,25 €", changed.balance)
        assertEquals(listOf(0, 1), changed.day(day).map { it.quantity })
        assertEquals(second.line, changed.day(day).single { it.booked }.line)
        assertEquals(original.meals, DemoPlan(DemoAccount.MIA).week(start)?.meals)
        assertNotNull(demo.week(demo.dates.last()))
        assertEquals(changed.meals, demo.week(start)?.meals)
        val booked = changed.day(day).single { it.booked }
        assertEquals(BookingAction.CANCEL, demo.action(changed, booked, parent))
        val cancelled = requireNotNull(demo.submit(changed, booked, parent))
        assertEquals(original.meals, cancelled.meals)
        assertEquals(original.balance, cancelled.balance)
    }

    @Test fun balancesIncludeBothWeeksAndStaySeparate() {
        val ben = DemoPlan(DemoAccount.BEN)
        val other = requireNotNull(ben.week(start))
        val tuesday = start.plusDays(1).toString()
        assertEquals("18,30 €", other.balance)
        assertEquals("3,00 €", other.day(tuesday).first().price)
        assertEquals("3,50 €", original.day(tuesday).first().price)
        assertEquals("2", other.day(tuesday).single { it.booked }.line)
        assertEquals("1", original.day(tuesday).single { it.booked }.line)
        assertNull(ben.submit(other, original.day(tuesday).first(), parent))
        val cheaper = ben.submit(other, other.day(tuesday).first(), parent)
        assertEquals("18,90 €", cheaper?.balance)
        val second = requireNotNull(ben.week(ben.dates.last()))
        assertEquals("18,90 €", second.balance)
        ben.submit(second, second.meals.last(), parent)
        assertEquals("16,55 €", ben.week(start)?.balance)
        assertEquals(original.balance, demo.week(start)?.balance)
        assertEquals(original.meals, demo.week(start)?.meals)
    }

    @Test fun respectsClosedDaysDeliveryAndStudentPermissions() {
        val changeOnly = PlanAccess(true, setOf(StudentPermission.CHANGE))
        for (meal in original.day(original.start) + original.meals.last()) {
            assertNull(demo.submit(original, meal, parent))
        }
        val (booked, alternative) = original.day(start.plusDays(1).toString())
        assertNull(demo.submit(original, booked, changeOnly))
        assertNull(demo.submit(original, original.day(start.plusDays(3).toString()).first(), changeOnly))
        assertNull(demo.submit(original, alternative, PlanAccess(true)))
        assertNotNull(demo.submit(original, alternative, changeOnly))
    }

    @Test fun demoStudentPinLifecycleLockoutAndParentModePinChange() {
        val guard = DemoStudent()
        assertFalse(guard.active)
        assertFalse(guard.hasPin)
        assertEquals(defaultPermissions, guard.permissions)
        assertNotNull(guard.verifyPin("1234", "1234", false, 0L))
        assertNotNull(guard.verifyPin("12345", "12346", false, 0L))
        assertNotNull(guard.verifyPin("12345", "", true, 0L))
        assertFalse(guard.hasPin)
        assertFalse(guard.active)

        assertNull(guard.verifyPin("12345", "12345", false, 0L))
        assertTrue(guard.active)
        assertTrue(guard.hasPin)
        assertNotNull(guard.verifyPin("12345", "12345", false, 0L))

        val changeOnly = setOf(StudentPermission.CHANGE)
        guard.savePermissions(changeOnly)
        assertEquals(changeOnly, guard.permissions)

        repeat(3) { assertNotNull(guard.verifyPin("00000", "", true, 1_000L)) }
        assertEquals(3, guard.attempts.failures)
        assertTrue(guard.attempts.secondsLeft(1_000L) > 0)
        assertNotNull(guard.verifyPin("12345", "", true, 10_000L))
        assertNull(guard.verifyPin("12345", "", true, 32_000L))
        assertEquals(0, guard.attempts.failures)

        assertNotNull(guard.changePin("99999", "54321", "54321", 33_000L))
        assertNotNull(guard.changePin("12345", "12345", "12345", 34_000L))
        assertNotNull(guard.changePin("12345", "54321", "54320", 35_000L))
        assertNull(guard.changePin("12345", "54321", "54321", 36_000L))
        assertTrue(guard.active)
        assertEquals(changeOnly, guard.permissions)
        assertNotNull(guard.verifyPin("12345", "", true, 37_000L))
        assertNull(guard.verifyPin("54321", "", true, 38_000L))

        guard.disable()
        assertFalse(guard.active)
        assertTrue(guard.hasPin)
        assertEquals(changeOnly, guard.permissions)
        assertNull(guard.changePin("54321", "01234", "01234", 39_000L))
        assertFalse(guard.active)
        assertEquals(changeOnly, guard.permissions)
        assertNotNull(guard.verifyPin("54321", "", false, 40_000L))
        assertNull(guard.verifyPin("01234", "", false, 41_000L))
        assertTrue(guard.active)
        assertEquals(changeOnly, guard.permissions)
    }

    @Test fun demoStudentEnforcesChangeOnlyPricesAndBalanceSeparately() {
        val guard = DemoStudent()
        assertNull(guard.verifyPin("12345", "12345", false, 0L))
        guard.savePermissions(setOf(StudentPermission.CHANGE))
        val changeOnly = PlanAccess(guard.active, guard.permissions)

        val tuesday = start.plusDays(1).toString()
        val thursday = start.plusDays(3).toString()
        val (bookedTue, openTue) = original.day(tuesday)
        val (openThu1, openThu2) = original.day(thursday)
        assertNull(demo.action(original, bookedTue, changeOnly))
        assertEquals(BookingAction.CHANGE, demo.action(original, openTue, changeOnly))
        assertNull(demo.action(original, openThu1, changeOnly))
        assertNull(demo.action(original, openThu2, changeOnly))
        assertFalse(changeOnly.showPrices(true))
        assertFalse(changeOnly.allows(StudentPermission.BALANCE))
        assertFalse(changeOnly.allows(StudentPermission.THEME))
        assertFalse(changeOnly.allows(StudentPermission.RATE))
        assertFalse(changeOnly.allows(StudentPermission.ICON))

        val hiddenView = original.studentView(guard.permissions)
        assertNull(hiddenView.balance)
        assertTrue(hiddenView.meals.all { it.price == null && !it.open })

        val changed = requireNotNull(demo.submit(original, openTue, changeOnly))
        assertEquals("23,90 €", changed.balance)

        guard.savePermissions(setOf(StudentPermission.CHANGE, StudentPermission.PRICES))
        val pricesOnly = PlanAccess(guard.active, guard.permissions)
        assertTrue(pricesOnly.showPrices(false))
        assertFalse(pricesOnly.allows(StudentPermission.BALANCE))
        val pricesView = changed.studentView(guard.permissions)
        assertNull(pricesView.balance)
        assertEquals("3,50 €", pricesView.day(tuesday).first().price)
        assertEquals("4,10 €", pricesView.day(tuesday).last().price)

        guard.savePermissions(setOf(StudentPermission.CHANGE, StudentPermission.BALANCE))
        val balanceOnly = PlanAccess(guard.active, guard.permissions)
        assertFalse(balanceOnly.showPrices(true))
        assertTrue(balanceOnly.allows(StudentPermission.BALANCE))
        val balanceView = changed.studentView(guard.permissions)
        assertEquals("23,90 €", balanceView.balance)
        assertTrue(balanceView.meals.all { it.price == null })
    }

    @Test fun archiveWeeksStayReadOnlySeparateAndRespectStudentView() {
        val ben = DemoPlan(DemoAccount.BEN)
        val expectedDates = listOf(
            LocalDate.of(2026, 4, 13),
            LocalDate.of(2026, 4, 20),
            LocalDate.of(2026, 4, 27),
            LocalDate.of(2026, 5, 4)
        )
        assertEquals(expectedDates, demo.dates)
        assertEquals(expectedDates, ben.dates)
        val allRights = PlanAccess(true, StudentPermission.entries.toSet())

        for (archiveStart in expectedDates.take(2)) {
            assertTrue(DemoPlan.isArchive(archiveStart))
            val miaWeek = requireNotNull(demo.week(archiveStart))
            val benWeek = requireNotNull(ben.week(archiveStart))
            assertNull(miaWeek.balance)
            assertNull(benWeek.balance)
            assertTrue(miaWeek.stamp > 0)
            assertTrue(benWeek.stamp > 0)
            assertNotEquals(
                miaWeek.meals.filter { it.booked }.map { it.date to it.line },
                benWeek.meals.filter { it.booked }.map { it.date to it.line }
            )
            for (meal in miaWeek.meals) {
                assertFalse(meal.open)
                if (meal.booked) assertTrue(meal.delivered)
                assertNull(demo.action(miaWeek, meal, parent))
                assertNull(demo.action(miaWeek, meal, allRights))
                assertNull(demo.submit(miaWeek, meal, parent))
                assertNotEquals("plate", meal.dishMatch.icon)
            }
            val firstMiaPrice = miaWeek.meals.first().price
            val firstBenPrice = benWeek.meals.first().price
            assertNotNull(firstMiaPrice)
            assertNotNull(firstBenPrice)
            assertNotEquals(firstMiaPrice, firstBenPrice)

            val hiddenStudent = miaWeek.studentView(defaultPermissions)
            assertNull(hiddenStudent.balance)
            assertTrue(hiddenStudent.meals.all { it.price == null && !it.open })
            assertEquals(
                miaWeek.meals.count { it.delivered },
                hiddenStudent.meals.count { it.delivered }
            )
            val pricesStudent = miaWeek.studentView(setOf(StudentPermission.PRICES))
            assertNull(pricesStudent.balance)
            assertEquals(firstMiaPrice, pricesStudent.meals.first().price)
        }
        assertFalse(DemoPlan.isArchive(DemoPlan.currentStart))
        assertEquals("24,50 €", demo.week(start)?.balance)
        assertEquals("18,30 €", ben.week(start)?.balance)
    }

    @Test fun widgetDaysReflectBookingsAndCustomIconsWithoutPricesOrBalance() {
        val ben = DemoPlan(DemoAccount.BEN)
        val wed = DemoPlan.widgetDate
        val thu = wed.plusDays(1)

        val miaSingle = demo.widgetDays(wide = false)
        assertEquals(listOf(wed), miaSingle.keys.toList())
        assertTrue(miaSingle.getValue(wed).booked)
        assertEquals("✓ Gebucht", miaSingle.getValue(wed).status)
        assertFalse(miaSingle.getValue(wed).toString().contains("€"))

        val miaTwo = demo.widgetDays(wide = true)
        assertEquals(listOf(wed, thu), miaTwo.keys.toList())
        assertTrue(miaTwo.getValue(wed).booked)
        assertFalse(miaTwo.getValue(thu).booked)
        assertEquals("Keine Bestellung", miaTwo.getValue(thu).title)
        assertEquals("", miaTwo.getValue(thu).icon)

        val benTwo = ben.widgetDays(wide = true)
        assertTrue(benTwo.getValue(wed).booked)
        assertEquals("Gemüserisotto", benTwo.getValue(wed).title)
        assertTrue(benTwo.getValue(thu).booked)
        assertEquals("✓ Gebucht", benTwo.getValue(thu).status)

        val wedMeal = original.day(wed.toString()).single { it.booked }
        demo.preferences["icon:${wedMeal.key}"] = "pizza"
        val thuTarget = original.day(thu.toString()).first()
        assertNotNull(demo.submit(original, thuTarget, parent))

        val miaUpdated = demo.widgetDays(wide = true)
        assertEquals("pizza", miaUpdated.getValue(wed).icon)
        assertTrue(miaUpdated.getValue(thu).booked)
        assertEquals("✓ Gebucht", miaUpdated.getValue(thu).status)
        for (day in miaUpdated.values) {
            assertFalse(day.toString().contains("€"))
            assertFalse(day.toString().contains("20,60"))
        }
        assertNotEquals("pizza", ben.widgetDays(wide = false).getValue(wed).icon)
        assertTrue(ben.widgetDays(wide = false).getValue(wed).booked)
    }
}
