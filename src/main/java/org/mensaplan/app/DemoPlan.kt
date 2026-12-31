package org.mensaplan.app

import androidx.compose.runtime.*
import java.time.LocalDate

internal enum class DemoAccount(val label: String, val initialCents: Int, val discountCents: Int, val accent: AccountAccent) {
    MIA("Mia", 2450, 0, AccountAccent.DENIM),
    BEN("Ben", 1830, 50, AccountAccent.PETROL)
}

private fun euros(cents: Int) = "%d,%02d €".format(java.util.Locale.GERMANY, cents / 100, cents % 100)

// A demo account owns only in-memory data. The starting balance already includes existing orders.
internal class DemoPlan(val account: DemoAccount) {
    companion object {
        val currentStart: LocalDate = LocalDate.of(2026, 4, 27)
        val widgetDate: LocalDate = LocalDate.of(2026, 4, 29)
        val importEnd: LocalDate = currentStart.minusWeeks(2)
        val importStart: LocalDate = importEnd.minusWeeks(2)
        val importDates = archiveWeeks(importStart, importEnd)
        fun isArchive(start: LocalDate) = start < currentStart
    }

    val preferences = mutableMapOf("prices" to "true")
    private val prices = offers.associate { (it.date to it.line) to (it.cents - account.discountCents).coerceAtLeast(0) }
    private fun buildWeek(start: LocalDate, rows: List<Offer>): Week {
        val archived = isArchive(start)
        return Week(start.toString(), rows.map { row ->
            val booked = if (account == DemoAccount.BEN) row.ben else row.mia
            val reason = when {
                row.reason.isNotBlank() -> row.reason
                archived && booked -> "Bestellung geliefert"
                else -> ""
            }
            Meal(row.date, row.line, row.title, booked, reason,
                price = if (row.cents == 0) null else euros(prices.getValue(row.date to row.line)),
                quantity = if (booked) 1 else 0, open = !archived && reason.isBlank())
        })
    }
    private val weeks = offersByWeek.filterKeys { it >= importEnd }
        .mapValues { (start, rows) -> buildWeek(start, rows) }.toMutableMap()
    var dates by mutableStateOf(weeks.keys.sorted())
        private set

    // Use the normal archive loop with a finite, account-local source. No portal or disk access.
    suspend fun importExamples(first: LocalDate, stopped: () -> Boolean, progress: suspend (Int, Int) -> Unit): Int {
        require(first in importDates)
        return importArchive(first, importEnd, stopped, completed = weeks::containsKey,
            read = { start -> buildWeek(start, offersByWeek.getValue(start)) },
            progress = progress,
            persist = { start, data ->
                weeks[start] = data
                dates = dates.including(start)
            })
    }

    private var balanceCents = account.initialCents

    fun week(start: LocalDate): Week? = weeks[start]?.let { stored ->
        if (isArchive(start)) {
            val archivedAt = start.plusDays(4).atTime(14, 0).atZone(berlin).toInstant().toEpochMilli()
            stored.copy(balance = null, stamp = archivedAt)
        } else {
            stored.copy(balance = euros(balanceCents), stamp = System.currentTimeMillis())
        }
    }

    // The sample calendar is fixed, independent of the device date.
    fun action(shown: Week, target: Meal, access: PlanAccess): BookingAction? =
        access.action(shown, target, currentStart)

    fun widgetDays(wide: Boolean, now: Long = System.currentTimeMillis()): Map<LocalDate, WidgetDay> {
        val previewDates = if (wide) listOf(widgetDate, widgetDate.plusDays(1)) else listOf(widgetDate)
        return previewDates.associateWith { date ->
            widgetDay(week(monday(date)), date, now) { preferences["icon:$it"].orEmpty() }
        }
    }

    fun submit(shown: Week, target: Meal, access: PlanAccess): Week? {
        val start = LocalDate.parse(shown.start)
        if (isArchive(start)) return null
        val current = weeks[start] ?: return null
        if (current.meals != shown.meals || shown.balance != euros(balanceCents)) return null
        val action = action(shown, target, access) ?: return null
        val previous = current.day(target.date).singleOrNull { it.booked }
        val refund = previous?.let { prices.getValue(it.date to it.line) } ?: 0
        val charge = if (action == BookingAction.CANCEL) 0 else prices.getValue(target.date to target.line)
        weeks[start] = current.copy(meals = current.meals.map { meal ->
            if (meal.date != target.date) meal else {
                val booked = meal == target && action != BookingAction.CANCEL
                meal.copy(booked = booked, quantity = if (booked) 1 else 0)
            }
        })
        balanceCents += refund - charge
        return week(start)
    }
}

// Simulated student mode and PIN strictly in memory; never reads or writes device protection.
internal class DemoStudent {
    var active by mutableStateOf(false)
        private set
    var permissions by mutableStateOf(defaultPermissions)
        private set
    var attempts by mutableStateOf(PinAttempts())
        private set
    private var pin: String? = null
    val hasPin get() = active || pin != null

    fun verifyPin(input: String, confirmation: String, accountAccess: Boolean, now: Long): String? {
        if (active != accountAccess) return "Bitte das Demo-Menü erneut öffnen."
        val configured = accountAccess || hasPin
        val error = if (configured) {
            val (next, result) = attempts.verify(input, now) { pin }
            attempts = next
            result
        } else {
            checkPin(input, confirmation, false, null)
        }
        if (error == null && !accountAccess) {
            if (!configured) pin = input
            active = true
        }
        return error
    }

    fun changePin(current: String, replacement: String, confirmation: String, now: Long): String? {
        val (next, verified) = attempts.verify(current, now) { pin }
        attempts = next
        val error = verified ?: checkReplacement(current, replacement, confirmation)
        if (error == null) pin = replacement
        return error
    }

    fun savePermissions(value: Set<StudentPermission>) {
        permissions = value.toSet()
    }

    fun disable() {
        active = false
    }
}

private data class Offer(
    val date: String, val line: String, val title: String, val cents: Int,
    val mia: Boolean = false, val ben: Boolean = false, val reason: String = ""
)

private val offers = listOf(
    Offer("2026-03-30", "1", "Gemüselasagne «V»", 395, mia = true),
    Offer("2026-03-31", "1", "Kartoffelsuppe, mit Brötchen «V»", 320, ben = true),
    Offer("2026-04-01", "1", "Seelachsfilet, mit Reis «F»", 425, mia = true, ben = true),
    Offer("2026-04-02", "1", "Spinat, mit Rührei «V»", 350, mia = true),
    Offer("2026-04-07", "1", "Ravioli, mit Tomatensoße «V»", 360, mia = true),
    Offer("2026-04-08", "1", "Hähnchenkeule, mit Reis «G»", 420, ben = true),
    Offer("2026-04-09", "1", "Kartoffelgratin «V»", 380, mia = true, ben = true),
    Offer("2026-04-10", "1", "Milchreis, mit Apfelmus «V»", 310, ben = true),
    Offer("2026-04-13", "1", "Käsespätzle, mit Röstzwiebeln «V»", 370, mia = true),
    Offer("2026-04-13", "2", "Putengeschnetzeltes, mit Reis «G»", 420, ben = true),
    Offer("2026-04-14", "1", "Tomatensuppe, mit Brötchen «V»", 320, mia = true, ben = true),
    Offer("2026-04-14", "2", "Bratwurst, mit Kartoffelpüree «S»", 410),
    Offer("2026-04-15", "1", "Pfannkuchen, mit Apfelmus «V»", 340, mia = true),
    Offer("2026-04-15", "2", "Seelachsfilet, mit Salzkartoffeln «F»", 435, ben = true),
    Offer("2026-04-16", "1", "Chili sin Carne, mit Reis «V»", 380),
    Offer("2026-04-16", "2", "Hähnchenschnitzel, mit Erbsen «G»", 430, ben = true),
    Offer("2026-04-17", "1", "Milchreis, mit Zimt und Zucker «V»", 310, mia = true, ben = true),
    Offer("2026-04-17", "2", "Grießbrei, mit Fruchtsoße «V»", 300),
    Offer("2026-04-20", "1", "Nudelauflauf, mit Brokkoli «V»", 365, mia = true),
    Offer("2026-04-20", "2", "Rinderhacksteak, mit Kartoffelpüree «R»", 430, ben = true),
    Offer("2026-04-21", "1", "Kartoffelsuppe, mit Würstchen «S»", 360, ben = true),
    Offer("2026-04-21", "2", "Gemüsepfanne, mit Couscous «V»", 375, mia = true),
    Offer("2026-04-22", "1", "Hähnchenkeule, mit Kartoffeln «G»", 440),
    Offer("2026-04-22", "2", "Spinat, mit Rührei und Kartoffeln «V»", 355, mia = true),
    Offer("2026-04-23", "1", "Kaiserschmarrn, mit Apfelmus «V»", 345, mia = true, ben = true),
    Offer("2026-04-23", "2", "Lachsfilet, mit Nudeln «F»", 450),
    Offer("2026-04-24", "1", "Pizza Margherita «V»", 390, ben = true),
    Offer("2026-04-24", "2", "Gemüsesuppe, mit Brot «V»", 315, mia = true),
    Offer("2026-04-27", "1", "Spaghetti, mit Tomatensoße «V»", 350, true, true, "Bestellung geliefert"),
    Offer("2026-04-27", "2", "Rindergulasch, mit Brot «R»", 420),
    Offer("2026-04-28", "1", "Ofenkartoffel, mit Kräuterquark «V»", 350, mia = true),
    Offer("2026-04-28", "2", "Reispfanne mit Geflügel «G»", 410, ben = true),
    Offer("2026-04-29", "1", "Linsencurry, mit Reis «V»", 380, mia = true),
    Offer("2026-04-29", "2", "Gemüserisotto «V»", 360, ben = true),
    Offer("2026-04-30", "1", "Kartoffelgratin mit Schinken, Gurkensalat «S»", 390),
    Offer("2026-04-30", "2", "Salatteller. Tagestopping heute: Thunfisch «F»", 425, ben = true),
    Offer("2026-05-01", "1", "Tag der Arbeit", 0, reason = "Mensa geschlossen"),
    Offer("2026-05-04", "1", "Gemüselasagne «V»", 370, mia = true),
    Offer("2026-05-04", "2", "Fischstäbchen, mit Kartoffelpüree «F»", 420, ben = true),
    Offer("2026-05-05", "1", "Hähnchenfrikassee, mit Reis «G»", 415, mia = true),
    Offer("2026-05-05", "2", "Rührei, mit Kartoffeln «V»", 350),
    Offer("2026-05-06", "1", "Kartoffelpuffer, mit Apfelmus «V»", 320, mia = true, ben = true),
    Offer("2026-05-06", "2", "Vanillepudding, mit Kirschen «V»", 280),
    Offer("2026-05-07", "1", "Salatteller. Tagestopping, Feta «V»", 365, mia = true),
    Offer("2026-05-07", "2", "Obstsalat, mit Joghurt «V»", 310, ben = true),
    Offer("2026-05-08", "1", "Spätzle, mit Pilzsoße «V»", 380),
    Offer("2026-05-08", "2", "Apfelkuchen «V»", 285)
)

private val offersByWeek = offers.groupBy { monday(LocalDate.parse(it.date)) }
