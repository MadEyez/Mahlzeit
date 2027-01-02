package org.mensaplan.app

import android.app.Application
import android.content.SharedPreferences
import android.os.Looper
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.*
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.*
import org.junit.Assert.*
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class StabilityTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext.applicationContext as Application
    private val settings = app.getSharedPreferences("settings", 0)
    private val widgets = app.getSharedPreferences("widgets", 0)
    private val originalAppearance = settings.getString("appearance", null)
    private val originalAccounts = widgets.getStringSet("accounts", null)
    private val entries = app.getSharedPreferences("persistent-login-v1", 0)
    private val vault = LoginVault(app)
    private val name = "synthetic-a"
    private val a = accountId(name)
    private val b = accountId("synthetic-b")
    private val plans = listOf(a, b).associateWith { app.getSharedPreferences("plan-$it", 0) }
    private val start = initialWeek(today())
    private val firstDay = maxOf(start, today())
    private val weekKey = "week:$start"
    private val auth = """{"token":"test"}"""
    private val requests = ConcurrentLinkedQueue<String>()
    private val replies = ConcurrentLinkedQueue<Pair<Int, String>>()
    private var prepared = false
    @Volatile private var responseGate: CountDownLatch? = null

    // Keep fast mock responses from completing before the loading state is inspected.
    private fun whileResponsePending(block: () -> Unit) {
        val gate = CountDownLatch(1)
        responseGate = gate
        try {
            instrumentation.runOnMainSync { block() }
        } finally {
            gate.countDown()
            responseGate = null
        }
    }

    @Before fun prepare() {
        check(!settings.contains("last") && !settings.contains("student") && !settings.contains("studentPermissions"))
        check(entries.all.isEmpty())
        check(plans.values.all { it.all.isEmpty() } && widgets.all.keys.all { it == "accounts" })
        prepared = true
        vault.save(name, "synthetic")
        settings.edit().putString("last", a).putBoolean("student", true).commit()
        widgets.edit().putStringSet("accounts", plans.keys).putString("id:201", a).putString("id:202", b).commit()
    }

    @After fun cleanUp() {
        if (!prepared) return
        vault.clear()
        settings.edit().remove("last").remove("student").remove("studentPermissions")
            .putString("appearance", originalAppearance).commit()
        widgets.edit().remove("id:201").remove("id:202").putStringSet("accounts", originalAccounts).commit()
        plans.values.forEach { it.edit().clear().commit() }
    }

    private fun respond(body: String = "{}", code: Int = 200) { replies.add(code to body) }

    private fun plan(booked: Boolean = true, includeNextDay: Boolean = true): String {
        fun row(day: Long, order: Boolean) = """{"serviceDay":"${firstDay.plusDays(day)}","menuLine":"MENU_1",
            "menuName":"Essen $day","mealType":"LUNCH","orderPlaced":$order,"quantity":${if (order) 1 else 0},
            "disableRemoval":false,"disableOrdering":false}"""
        val rows = listOfNotNull(row(0, booked), if (includeNextDay) row(1, true) else null)
        return """{"orderPlaceholder":[${rows.joinToString()}]}"""
    }

    private fun load(prefs: SharedPreferences = settings, logins: LoginVault = vault): PlanModel {
        // Every request ends here, including unexpected writes.
        val sessions = Sessions {
            Portal("https://example.invalid/", OkHttpClient.Builder().addInterceptor { chain ->
                responseGate?.await(5, TimeUnit.SECONDS)
                requests.add(chain.request().url.encodedPath)
                val (code, body) = replies.poll() ?: (500 to "{}")
                Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                    .code(code).message("test").body(body.toResponseBody()).build()
            })
        }
        lateinit var model: PlanModel
        instrumentation.runOnMainSync { model = PlanModel(app, sessions, prefs, logins) }
        awaitIdle(model)
        return model
    }

    private fun awaitIdle(model: PlanModel) {
        val deadline = SystemClock.elapsedRealtime() + 5000
        while (model.busy && SystemClock.elapsedRealtime() < deadline) SystemClock.sleep(20)
        check(!model.busy)
    }

    private fun reload(model: PlanModel) {
        instrumentation.runOnMainSync { model.load(start) }
        awaitIdle(model)
    }

    private fun cancelFirstDay(model: PlanModel) {
        instrumentation.runOnMainSync {
            model.savePermissions(setOf(StudentPermission.CANCEL))
        }
        awaitIdle(model)
        instrumentation.runOnMainSync {
            model.confirm = model.week!!.day(firstDay.toString()).single()
            model.submit()
        }
        awaitIdle(model)
    }

    @Test fun restartAndWidgetCannotSwitchFromOfflineStudentToRememberedAccount() {
        settings.edit().putString("last", b).commit()
        val week = Week(start.toString(), listOf(Meal(start.toString(), "1", "Essen B", true)))
        plans.getValue(b).edit().putString(weekKey, Json.encodeToString(week)).commit()
        val model = load()
        assertTrue(name in model.users)
        assertFalse(model.online)
        assertEquals("Essen B", model.week!!.meals.single().title)
        runBlocking(Dispatchers.Main) { model.openWidget(201) }
        assertEquals(b, settings.getString("last", null))
        assertNull(app.widgetAccount(201))
        assertEquals(b, app.widgetAccount(202))
        assertEquals("Essen B", model.week!!.meals.single().title)
        plans.getValue(b).edit().remove(weekKey).commit()
        assertTrue(load().loginScreen)
        settings.edit().remove("last").commit()
        assertTrue(load().loginScreen)
        assertTrue(requests.isEmpty())
    }

    @Test fun weekTimeStaysCompactAcrossSwipeAndShowsSavedDataAfterFailure() {
        respond(auth)
        respond(plan())
        val model = load()
        val next = start.plusWeeks(1)
        assertTrue(model.compactWeekTime(next, active = false))
        respond(plan(includeNextDay = false).replace(firstDay.toString(), next.toString()))
        instrumentation.runOnMainSync {
            model.load(next)
            assertFalse(model.live)
            assertTrue(model.compactWeekTime(start, active = true))
            assertTrue(model.compactWeekTime(next, active = false))
        }
        awaitIdle(model)
        assertTrue(model.live)
        assertEquals(next.toString(), model.week?.start)
        assertTrue(model.compactWeekTime(next, active = true))

        respond(code = 500)
        instrumentation.runOnMainSync {
            model.load(next)
            assertFalse(model.live)
            assertTrue(model.compactWeekTime(next, active = true))
        }
        awaitIdle(model)
        assertFalse(model.compactWeekTime(next, active = true))
        instrumentation.runOnMainSync { model.openArchive(start) }
        awaitIdle(model)
        assertFalse(model.compactWeekTime(start, active = true))
    }

    @Test fun bookingKeepsButtonSpaceAndTimestampUntilTheResultArrives() {
        respond(auth)
        respond(plan())
        val model = load()
        val week = requireNotNull(model.week)
        val meal = week.day(firstDay.toString()).single()
        instrumentation.runOnMainSync {
            model.savePermissions(setOf(StudentPermission.CANCEL, StudentPermission.DIRECT_BOOKING))
        }
        awaitIdle(model)
        respond(plan())
        respond()
        respond(plan(booked = false))
        whileResponsePending {
            model.requestBooking(meal, BookingAction.CANCEL)
            assertTrue(model.busy)
            assertNull(model.allowedAction(meal))
            assertEquals(BookingAction.CANCEL, model.actionPlaceholder(week, meal, active = true))
            assertTrue(model.compactWeekTime(start, active = true))
        }
        awaitIdle(model)
        assertEquals(ChangeStatus.VERIFIED.message, model.bookingConfirmation?.message)
        assertEquals("", model.notice)
        assertNull(model.actionPlaceholder(week, meal, active = true))
    }

    @Test fun cachedActionReservesSpaceDuringPreviewAndReload() {
        respond(auth)
        respond(plan(booked = false, includeNextDay = false))
        val model = load()
        val week = requireNotNull(model.week)
        val meal = week.meals.single()
        assertNull(model.actionPlaceholder(week, meal, active = false))
        instrumentation.runOnMainSync { model.savePermissions(setOf(StudentPermission.ORDER)) }
        awaitIdle(model)
        assertEquals(BookingAction.ORDER, model.actionPlaceholder(week, meal, active = false))
        assertNull(model.actionPlaceholder(week, meal, active = true))
        assertEquals(BookingAction.ORDER, model.allowedAction(meal))

        respond(code = 500)
        whileResponsePending {
            model.load(start)
            assertTrue(model.busy)
            assertNull(model.allowedAction(meal))
            assertEquals(BookingAction.ORDER, model.actionPlaceholder(week, meal, active = true))
        }
        awaitIdle(model)
        assertNull(model.actionPlaceholder(week, meal, active = true))
        assertNull(model.allowedAction(meal))
        respond(plan(booked = false, includeNextDay = false))
        reload(model)
        assertEquals(BookingAction.ORDER, model.allowedAction(meal))
        assertNull(model.actionPlaceholder(week, meal, active = true))
    }

    @Test fun technicalLoginFailureAndExpiredRenewedSessionAllowNextRead() {
        respond()
        val model = load()
        assertTrue(vault.contains(name))
        respond(auth)
        respond(code = 401)
        reload(model)
        assertTrue(vault.contains(name))
        respond(auth)
        respond(plan())
        reload(model)
        assertTrue(model.live)
        assertEquals(3, requests.count { it == "/auth" })
    }

    @Test fun rejectedSavedCredentialsRequireManualLogin() {
        respond(code = 401)
        val model = load()
        assertFalse(model.online)
        assertFalse(vault.contains(name))
        assertEquals(listOf("/auth"), requests.toList())
    }

    @Test fun rejectedManualLoginDoesNotRemoveAnotherAccountsSavedPassword() {
        respond(auth)
        respond(plan())
        val model = load()
        respond(code = 401)
        instrumentation.runOnMainSync { model.login("synthetic-b", "wrong", true) }
        awaitIdle(model)
        assertTrue(vault.contains(name))
        assertEquals(name, model.user)
        assertTrue(model.online)
    }

    @Test fun expiryBeforeOrAfterWriteNeverReplaysTheChange() {
        respond(auth)
        respond(plan())
        val model = load()
        respond(code = 401)
        cancelFirstDay(model)
        assertFalse(model.live)
        assertTrue(vault.contains(name))
        assertEquals(1, requests.count { it == "/auth" })
        assertFalse(requests.any { it.startsWith("/cancel_order/") })
        respond(auth)
        respond(plan())
        reload(model)
        respond(plan())
        respond()
        respond(code = 401)
        cancelFirstDay(model)
        assertFalse(model.live)
        assertTrue(vault.contains(name))
        assertEquals(ChangeStatus.UNKNOWN.message, model.notice)
        assertNull(model.bookingConfirmation)
        assertEquals(2, requests.count { it == "/auth" })
        respond(auth)
        respond(plan(booked = false))
        reload(model)
        assertTrue(model.live)
        assertEquals(3, requests.count { it == "/auth" })
        assertEquals(1, requests.count { it.startsWith("/cancel_order/") })
    }

    @Test fun temporarilyUnreadableVaultCanRecoverOnNextRead() {
        val original = entries.getString(a, null)
        entries.edit().putString(a, "unreadable").commit()
        val model = load()
        assertTrue(requests.isEmpty())
        assertTrue(vault.contains(name))
        entries.edit().putString(a, original).commit()
        respond(auth)
        respond(plan())
        reload(model)
        assertTrue(model.live)
        entries.edit().putString(a, "unreadable").commit()
        respond(code = 401)
        reload(model)
        assertTrue(vault.contains(name))
        entries.edit().putString(a, original).commit()
        respond(auth)
        respond(plan())
        reload(model)
        assertTrue(model.live)
    }

    @Test fun confirmedChangeAndStoredNextDaySurvivePartialResponse() {
        respond(auth)
        respond(plan())
        val model = load()
        respond(plan())
        respond()
        respond(plan(booked = false, includeNextDay = false))
        cancelFirstDay(model)
        assertEquals(ChangeStatus.VERIFIED.message, model.bookingConfirmation?.message)
        assertEquals("", model.notice)
        assertFalse(model.live)
        assertFalse(model.compactWeekTime(start, active = true))
        val saved = Json.decodeFromString<Week>(plans.getValue(a).getString(weekKey, null)!!)
        assertEquals(saved, model.week)
        assertFalse(saved.day(firstDay.toString()).single().booked)
        assertTrue(widgetDay(saved, firstDay.plusDays(1), saved.stamp) { "" }.booked)
        assertEquals(1, requests.count { it.startsWith("/cancel_order/") })
    }

    @Test fun failedRecheckRemainsUnresolvedThroughRestartUntilCompleteRead() {
        respond(auth)
        respond(plan())
        val model = load()
        respond(plan())
        respond()
        respond(code = 500)
        cancelFirstDay(model)
        assertFalse(model.live)
        vault.remove(name)
        val offline = load()
        assertEquals("Status unklar", widgetDay(offline.week, firstDay, 0) { "" }.status)
        vault.save(name, "synthetic")
        respond(auth)
        respond("""{"orderPlaceholder":[]}""")
        val restored = load()
        assertFalse(restored.live)
        assertEquals("Status unklar", widgetDay(restored.week, firstDay, 0) { "" }.status)
        respond(plan(booked = false))
        reload(restored)
        assertTrue(restored.live)
        assertEquals("Keine Bestellung", widgetDay(restored.week, firstDay, 0) { "" }.title)
        assertEquals(1, requests.count { it.startsWith("/cancel_order/") })
    }

    @Test fun deliveredMondayDoesNotBlockFreshFridayAndOnlyFridayIsWritten() {
        val friday = start.plusDays(4).toString()
        val monday = Meal(start.toString(), "MENU_1", "Menü 1", true, "Bestellung geliefert")
        val store = PlanStore(app, a)
        store.save(Week(start.toString(), listOf(monday), stamp = 10L))
        fun response(booked: Boolean) = plan(booked, false).replace(firstDay.toString(), friday)
        respond(auth)
        respond(response(true))
        val model = load()
        val target = model.week!!.day(friday).single()
        assertNull(model.allowedAction(target))
        instrumentation.runOnMainSync {
            model.confirm = target
            model.submit()
        }
        assertEquals(2, requests.size)
        instrumentation.runOnMainSync { model.savePermissions(setOf(StudentPermission.CANCEL)) }
        awaitIdle(model)
        assertNull(model.allowedAction(monday))
        assertEquals(BookingAction.CANCEL, model.allowedAction(target))
        respond(response(true))
        respond()
        respond(response(false))
        instrumentation.runOnMainSync {
            model.confirm = target
            model.submit()
        }
        awaitIdle(model)
        assertEquals(ChangeStatus.VERIFIED.message, model.bookingConfirmation?.message)
        assertEquals("", model.notice)
        assertEquals(listOf("/auth", "/" + weekPath(start), "/" + weekPath(start),
            "/cancel_order/$friday/MENU_1", "/" + weekPath(start)), requests.toList())
        val saved = store.week(start)!!
        assertEquals(model.week, saved)
        assertEquals(10L, saved.dayStamp(monday.date))
        assertEquals(listOf(monday), saved.day(monday.date))
        assertFalse(saved.day(friday).single().booked)
        assertTrue(widgetDay(saved, start, 10L) { "" }.booked)
    }

    // Model Android's in-memory publication even when commit returns false.
    private class FailedWrites(private val real: SharedPreferences) : SharedPreferences by real {
        var commits = 0
        override fun edit(): SharedPreferences.Editor {
            val editor = real.edit()
            return object : SharedPreferences.Editor by editor {
                override fun commit(): Boolean {
                    assertNotSame(Looper.getMainLooper(), Looper.myLooper())
                    commits++
                    editor.apply()
                    return false
                }
            }
        }
    }

    @Test fun failedRightsWriteDoesNotGrantAccessEvenAfterReload() {
        val rights = setOf(StudentPermission.CHANGE)
        settings.edit().putStringSet("studentPermissions", rights.map { it.name }.toSet()).commit()
        val failed = FailedWrites(settings)
        respond(auth)
        respond(plan())
        val model = load(failed)
        var success = false
        instrumentation.runOnMainSync {
            model.savePermissions(setOf(StudentPermission.CANCEL)) { success = true }
        }
        awaitIdle(model)
        assertEquals(2, failed.commits)
        assertFalse(success)
        assertTrue("nicht gespeichert" in model.notice)
        assertEquals(rights, model.permissions)
        assertNull(model.allowedAction(model.week!!.day(firstDay.toString()).single()))
        respond(auth)
        respond(plan())
        assertEquals(rights, load().permissions)
    }

    @Test fun failedCredentialRemovalNeverReportsSuccessOrErasesThePlan() {
        val failed = FailedWrites(entries)
        respond(auth)
        respond(plan())
        val model = load(logins = LoginVault(failed, "persistent-login-v1"))
        for (operation in listOf({ model.forget() }, { model.logout(true) }, { model.logout(false, true) })) {
            instrumentation.runOnMainSync { operation() }
            awaitIdle(model)
            assertTrue("nicht gelöscht" in model.notice)
            assertTrue(model.remembered)
            assertEquals(name, model.user)
            assertEquals(model.week, PlanStore(app, a).week(start))
            assertEquals(a, settings.getString("last", null))
        }
        assertEquals(6, failed.commits)
        assertTrue(vault.contains(name))
    }

    @Test fun failedAppearanceWriteKeepsCurrentTheme() {
        settings.edit().putString("appearance", Appearance.DARK.name).commit()
        val failed = FailedWrites(settings)
        respond(auth)
        respond(plan())
        val model = load(failed)
        instrumentation.runOnMainSync { model.chooseAppearance(Appearance.LIGHT) }
        awaitIdle(model)
        assertEquals(2, failed.commits)
        assertTrue("nicht gespeichert" in model.notice)
        assertEquals(Appearance.DARK, model.appearance)
        assertEquals(Appearance.DARK.name, settings.getString("appearance", null))
    }

    @Test fun forgettingLoginKeepsTheOfflinePlanAndOtherAccountData() {
        settings.edit().putBoolean("student", false).commit()
        respond(auth)
        respond(plan())
        val model = load()
        val dates = model.dates()
        instrumentation.runOnMainSync {
            model.put("rating:test", "+")
            model.put("icon:test", "Bild A")
            model.put("weekdays", "15")
            model.forget()
        }
        awaitIdle(model)
        assertFalse(model.remembered)
        assertSame(dates, model.dates())
        val offline = load()
        assertFalse(offline.online)
        assertFalse(offline.compactWeekTime(start, active = true))
        assertFalse(offline.compactWeekTime(start, active = false))
        assertEquals(model.week, offline.week)
        assertEquals("15", offline.preference("weekdays"))
        assertEquals("+", offline.preference("rating:test"))
        assertEquals("Bild A", PlanStore(app, a).preference("icon:test"))
        assertTrue(plans.getValue(b).all.isEmpty())
        val cached = requireNotNull(offline.week)
        val meal = cached.meals.first()
        assertEquals(BookingAction.CANCEL, cached.action(meal))
        assertNull(offline.allowedAction(meal))
        assertNull(offline.actionPlaceholder(cached, meal, active = false))
    }

    @Test fun resumeAfterFailedReadSkipsTheStoredWeekAndRetainsItsBookedPlaceholder() {
        settings.edit().putBoolean("student", false).commit()
        val recent = monday(today()).minusWeeks(1)
        val first = recent.minusWeeks(1)
        fun archive(date: LocalDate) = """{"orderPlaceholder":[
            {"serviceDay":"$date","menuLine":"MENU_1","menuLineDesignation":"Menü 1","orderPlaced":true},
            {"serviceDay":"$date","menuLine":"MENU_2","menuName":"Reis","orderPlaced":false}]}"""
        fun runImport(code: Int): PlanModel {
            respond(auth)
            respond(plan())
            val model = load()
            if (code != 200) respond(archive(recent))
            respond(archive(first), code)
            instrumentation.runOnMainSync { model.importFrom(first) }
            awaitIdle(model)
            return model
        }
        val interrupted = runImport(500)
        assertEquals(first.toString(), interrupted.preference("done:$recent"))
        assertTrue(interrupted.preference("done:$first").isEmpty())
        val resumed = runImport(200)
        assertEquals(listOf(first, recent, start), resumed.dates())
        assertEquals(1, requests.count { it == "/" + weekPath(recent) })
        assertEquals(2, requests.count { it == "/" + weekPath(first) })
        for (date in listOf(recent, first)) {
            instrumentation.runOnMainSync { resumed.openArchive(date) }
            awaitIdle(resumed)
            val meals = resumed.week!!.meals
            assertEquals(listOf("Menü 1", "Reis"), meals.map { it.title })
            assertTrue(meals.first().booked)
            assertFalse(meals.last().booked)
            assertNull(resumed.allowedAction(meals.first()))
        }
    }

    @Test fun directBookingRespectsAccountAndStudentRights() {
        vault.remove(name)
        settings.edit().putBoolean("student", false).commit()
        val model = load()
        instrumentation.runOnMainSync {
            model.demoMode()
            val order = model.week!!.meals.first { model.allowedAction(it) == BookingAction.ORDER }
            model.requestBooking(order, BookingAction.ORDER)
            assertEquals(order, model.confirm)
            model.confirm = null
            model.put("directBooking", "true")
            model.switchDemoAccount(DemoAccount.BEN)
            assertFalse(model.directBooking)
            model.switchDemoAccount(DemoAccount.MIA)
            model.requestBooking(order, BookingAction.ORDER)
            assertNull(model.confirm)
            val booked = model.week!!.day(order.date).single { it.booked }
            model.requestBooking(booked, BookingAction.CANCEL)
            assertNull(model.confirm)
            assertFalse(model.week!!.day(order.date).any { it.booked })

            model.savePermissions(setOf(StudentPermission.CHANGE))
            model.verifyStudentPin("12345", "12345", false) { assertNull(it) }
            val change = model.week!!.meals.first { model.allowedAction(it) == BookingAction.CHANGE }
            model.requestBooking(change, BookingAction.CHANGE)
            assertEquals(change, model.confirm)
            model.savePermissions(setOf(StudentPermission.CHANGE, StudentPermission.DIRECT_BOOKING))
            model.requestBooking(change, BookingAction.CHANGE)
            assertNull(model.confirm)
            val changed = model.week!!.day(change.date).single { it.booked }
            assertEquals(change.line, changed.line)
            val after = model.week
            model.requestBooking(changed, BookingAction.CANCEL)
            model.requestBooking(order, BookingAction.ORDER)
            assertNull(model.confirm)
            assertEquals(after, model.week)
            model.exitDemo()
        }
        assertTrue(requests.isEmpty())
    }

    @Test fun demoSwitchSeparatesPreferencesOrdersAndPendingConfirmation() {
        vault.remove(name)
        settings.edit().putBoolean("student", false).commit()
        val model = load()
        val widgetState = widgets.all
        instrumentation.runOnMainSync {
            model.demoMode()
            model.put("prices", "false")
            model.put("rating:test", "+")
            model.put("icon:test", "rice")
            model.put("booked", "true")
            model.put("weekdays", "123")
            model.confirm = model.week!!.meals.first { model.allowedAction(it) == BookingAction.ORDER }
            model.switchDemoAccount(DemoAccount.BEN)
            model.submit()
        }
        assertNull(model.confirm)
        assertNull(model.account)
        assertEquals("Ben", model.headerName)
        assertEquals("18,30 €", model.week?.balance)
        assertTrue(model.showPrices)
        for (key in listOf("rating:test", "icon:test", "weekdays", "booked")) {
            assertEquals("", model.preference(key))
        }
        val second = model.dates().last()
        instrumentation.runOnMainSync { model.load(second) }
        awaitIdle(model)
        instrumentation.runOnMainSync {
            model.confirm = model.week!!.meals.last()
            model.submit()
            model.switchDemoAccount(DemoAccount.MIA)
        }
        assertEquals(second.toString(), model.week?.start)
        assertEquals("24,50 €", model.week?.balance)
        assertFalse(model.week!!.meals.last().booked)
        assertFalse(model.showPrices)
        assertEquals("+", model.preference("rating:test"))
        assertEquals("rice", model.preference("icon:test"))
        assertEquals("123", model.preference("weekdays"))
        assertEquals("true", model.preference("booked"))
        instrumentation.runOnMainSync { model.switchDemoAccount(DemoAccount.BEN) }
        assertEquals("15,95 €", model.week?.balance)
        assertTrue(model.week!!.meals.last().booked)
        instrumentation.runOnMainSync { model.exitDemo(); model.demoMode() }
        assertEquals("Mia", model.headerName)
        assertEquals("", model.preference("rating:test"))
        assertTrue(model.showPrices)
        instrumentation.runOnMainSync { model.switchDemoAccount(DemoAccount.BEN) }
        assertEquals("18,30 €", model.week?.balance)
        instrumentation.runOnMainSync { model.exitDemo() }
        assertEquals(a, model.account)
        assertEquals(widgetState, widgets.all)
        assertTrue(requests.isEmpty())
    }

    @Test fun demoThemeAndLateLoginLeaveDeviceDataUntouched() {
        vault.remove(name)
        settings.edit().putBoolean("student", false).commit()
        val model = load()
        val original = model.appearance
        val other = if (original == Appearance.DARK) Appearance.LIGHT else Appearance.DARK
        val stores = plans.values + listOf(settings, widgets, entries,
            app.getSharedPreferences("student-pin-v1", 0), app.getSharedPreferences("account-accents", 0))
        val snapshots = stores.map { it.all.toMap() }
        val changes = ConcurrentLinkedQueue<String>()
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key -> changes.add(key.orEmpty()) }
        stores.forEach { it.registerOnSharedPreferenceChangeListener(listener) }
        try {
            instrumentation.runOnMainSync {
                model.demoMode()
                model.chooseAppearance(other)
                model.switchDemoAccount(DemoAccount.BEN)
                model.put("prices", "false")
                model.put("icon:suppe", "pizza")
                model.chooseAccent(AccountAccent.PLUM)
                model.login("synthetic-b", "test", true)
            }
            awaitIdle(model)
            assertTrue(requests.isEmpty())
            assertEquals(other, model.appearance)
            assertNull(model.account)
            assertTrue(model.users.isEmpty())
            instrumentation.runOnMainSync { model.resetDemo() }
            assertEquals(original, model.appearance)
            instrumentation.runOnMainSync {
                model.chooseAppearance(other)
                model.exitDemo()
            }
            assertEquals(original, model.appearance)
            assertEquals(a, model.account)
            instrumentation.waitForIdleSync()
            assertTrue(changes.isEmpty())
            stores.forEachIndexed { index, store -> assertTrue(snapshots[index] == store.all) }
        } finally {
            stores.forEach { it.unregisterOnSharedPreferenceChangeListener(listener) }
        }
    }

    @Test fun demoPreservesManualRefreshAfterKeystoreRecovery() {
        val saved = entries.getString(a, null)
        entries.edit().putString(a, "unreadable").commit()
        val model = load()
        assertTrue(model.online)
        assertTrue(model.users.isEmpty())
        instrumentation.runOnMainSync {
            model.demoMode()
            model.exitDemo()
        }
        assertTrue(requests.isEmpty())
        assertTrue(model.online)
        entries.edit().putString(a, saved).commit()
        respond(auth)
        respond(plan())
        reload(model)
        assertTrue(model.live)
        assertEquals(listOf("/auth", "/" + weekPath(start)), requests.toList())
    }

    @Test fun demoBookingStaysOfflineAndResetsOnExit() {
        vault.remove(name)
        settings.edit().putBoolean("student", false).commit()
        val model = load()
        instrumentation.runOnMainSync { model.demoMode() }
        awaitIdle(model)
        val initial = requireNotNull(model.week)
        val target = initial.meals.first { model.allowedAction(it) == BookingAction.ORDER }
        instrumentation.runOnMainSync {
            model.confirm = target
            model.submit()
        }
        assertTrue(model.week!!.day(target.date).single { it.booked }.line == target.line)
        assertFalse(model.online)
        val first = DemoPlan.currentStart
        for (date in listOf(model.dates().last(), first)) {
            instrumentation.runOnMainSync { model.load(date) }
            awaitIdle(model)
        }
        assertEquals(target.line, model.week!!.day(target.date).single { it.booked }.line)
        instrumentation.runOnMainSync { model.exitDemo(); model.demoMode() }
        awaitIdle(model)
        assertEquals(initial.meals, model.week!!.meals)
        assertEquals(a, settings.getString("last", null))
        assertTrue(requests.isEmpty())
    }

    @Test fun returningFromDemoRestoresTheOfflineAccountAndSelectedArchiveWeek() {
        vault.remove(name)
        val store = PlanStore(app, a)
        val past = start.minusWeeks(2)
        val selected = Week(past.toString(), listOf(Meal(past.toString(), "1", "Reis", true)))
        store.save(selected)
        store.save(Week(start.toString(), emptyList()))
        store.put("alias", "Offline A")
        store.put("tuesday", "false")
        val model = load()
        instrumentation.runOnMainSync { model.openArchive(past) }
        awaitIdle(model)
        repeat(2) {
            instrumentation.runOnMainSync { model.demoMode() }
            awaitIdle(model)
            assertTrue(model.sample)
            instrumentation.runOnMainSync { model.switchDemoAccount(DemoAccount.BEN) }
            assertEquals(DemoAccount.MIA, model.demoAccount)
            assertFalse(model.showPrices)
            assertFalse(model.allows(StudentPermission.BALANCE))
            val second = model.dates().last()
            instrumentation.runOnMainSync { model.load(second) }
            awaitIdle(model)
            val example = requireNotNull(model.week)
            assertEquals(second.toString(), example.start)
            assertTrue(example.stamp > 0)
            instrumentation.runOnMainSync { model.load(second) }
            awaitIdle(model)
            assertEquals(example.meals, model.week?.meals)
            assertFalse(model.online)
            assertEquals(a, settings.getString("last", null))
            instrumentation.runOnMainSync { model.exitDemo() }
            assertTrue(model.loginScreen)
            assertEquals(selected, model.week)
            assertEquals("Offline A", model.headerName)
            assertFalse(DayOfWeek.TUESDAY in model.visibleWeekdays())
            assertEquals(listOf(past, start), model.dates())
        }
        assertTrue(requests.isEmpty())
    }

    @Test fun demoStudentModeAndPinStayIsolatedFromRealProtectionAndResetCleanly() {
        vault.remove(name)
        val pinVault = LoginVault(app, "student-pin-v1")
        val pinKeys = listOf("pinFailures", "pinUntil", "pinBoot", "pinElapsedUntil")
        check(!pinVault.contains("student") && pinKeys.none { settings.contains(it) })
        pinVault.save("student", "98765")
        settings.edit().putBoolean("student", false)
            .putStringSet("studentPermissions", setOf(StudentPermission.ORDER.name)).commit()
        try {
            val model = load()
            val widgetState = widgets.all
            assertFalse(model.student)
            assertTrue(model.hasPin)
            assertEquals(setOf(StudentPermission.ORDER), model.permissions)

            instrumentation.runOnMainSync { model.demoMode() }
            assertTrue(model.sample)
            assertFalse(model.deviceLocked)
            assertFalse(model.student)
            assertFalse(model.hasPin)
            assertEquals(defaultPermissions, model.permissions)

            var error: String? = "unset"
            instrumentation.runOnMainSync {
                model.savePermissions(setOf(StudentPermission.CHANGE))
                model.verifyStudentPin("12345", "12345", false) { error = it }
            }
            assertNull(error)
            assertTrue(model.student)
            assertTrue(model.hasPin)
            assertEquals(setOf(StudentPermission.CHANGE), model.permissions)
            assertFalse(model.showPrices)
            assertFalse(model.allows(StudentPermission.BALANCE))
            assertFalse(model.allows(StudentPermission.THEME))
            assertFalse(model.allows(StudentPermission.RATE))
            assertFalse(model.allows(StudentPermission.ICON))

            val first = DemoPlan.currentStart
            val tuesday = first.plusDays(1).toString()
            val thursday = first.plusDays(3).toString()
            val (bookedTue, openTue) = model.week!!.day(tuesday)
            val preview = requireNotNull(model.week)
            assertNull(model.actionPlaceholder(preview, bookedTue, active = false))
            assertEquals(BookingAction.CHANGE, model.actionPlaceholder(preview, openTue, active = false))
            assertNull(model.actionPlaceholder(preview, preview.day(thursday).first(), active = false))
            assertNull(model.allowedAction(bookedTue))
            assertEquals(BookingAction.CHANGE, model.allowedAction(openTue))
            assertNull(model.allowedAction(model.week!!.day(thursday).first()))

            instrumentation.runOnMainSync {
                model.confirm = openTue
                model.submit()
            }
            assertEquals(openTue.line, model.week!!.day(tuesday).single { it.booked }.line)
            assertEquals("23,90 €", model.week?.balance)

            instrumentation.runOnMainSync { model.savePermissions(setOf(StudentPermission.CHANGE, StudentPermission.PRICES)) }
            assertTrue(model.showPrices)
            assertFalse(model.allows(StudentPermission.BALANCE))
            instrumentation.runOnMainSync { model.savePermissions(setOf(StudentPermission.CHANGE, StudentPermission.BALANCE)) }
            assertFalse(model.showPrices)
            assertTrue(model.allows(StudentPermission.BALANCE))

            instrumentation.runOnMainSync { model.switchDemoAccount(DemoAccount.BEN) }
            assertEquals(DemoAccount.MIA, model.demoAccount)
            instrumentation.runOnMainSync { model.switchDemoAccountUnlocked(DemoAccount.BEN) }
            assertEquals(DemoAccount.BEN, model.demoAccount)
            assertTrue(model.student)
            assertEquals(setOf(StudentPermission.CHANGE, StudentPermission.BALANCE), model.permissions)

            val generation = model.accessGeneration
            instrumentation.runOnMainSync { model.lockStudentAccess() }
            assertTrue(model.accessGeneration > generation)

            repeat(2) {
                instrumentation.runOnMainSync { model.verifyStudentPin("00000", "", true) { error = it } }
                assertNotNull(error)
            }
            assertEquals(2, model.attempts.failures)
            assertEquals(0, settings.getInt("pinFailures", 0))

            instrumentation.runOnMainSync { model.changeStudentPin("12345", "54321", "54321") { error = it } }
            assertNull(error)
            assertTrue(model.student)
            assertEquals(setOf(StudentPermission.CHANGE, StudentPermission.BALANCE), model.permissions)
            assertEquals(0, model.attempts.failures)

            var closed = false
            instrumentation.runOnMainSync { model.disableStudentMode { closed = true } }
            assertTrue(closed)
            assertFalse(model.student)
            assertTrue(model.hasPin)
            instrumentation.runOnMainSync { model.changeStudentPin("54321", "11223", "11223") { error = it } }
            assertNull(error)
            assertFalse(model.student)
            instrumentation.runOnMainSync { model.verifyStudentPin("11223", "", false) { error = it } }
            assertNull(error)
            assertTrue(model.student)

            instrumentation.runOnMainSync { model.resetDemo() }
            assertTrue(model.sample)
            assertFalse(model.student)
            assertFalse(model.hasPin)
            assertEquals(defaultPermissions, model.permissions)
            assertEquals(DemoAccount.MIA, model.demoAccount)
            assertEquals("24,50 €", model.week?.balance)
            assertEquals(0, model.attempts.failures)

            instrumentation.runOnMainSync {
                model.savePermissions(setOf(StudentPermission.BALANCE))
                model.verifyStudentPin("22334", "22334", false) { error = it }
            }
            assertNull(error)
            assertTrue(model.student)
            instrumentation.runOnMainSync { model.exitDemo() }
            assertFalse(model.sample)
            assertFalse(model.student)
            assertTrue(model.hasPin)
            assertEquals(setOf(StudentPermission.ORDER), model.permissions)
            assertEquals("98765", pinVault.password("student"))
            assertFalse(settings.getBoolean("student", true))
            assertEquals(setOf(StudentPermission.ORDER.name), settings.getStringSet("studentPermissions", null))
            assertEquals(0, settings.getInt("pinFailures", 0))
            assertEquals(widgetState, widgets.all)
            assertTrue(requests.isEmpty())
        } finally {
            pinVault.remove("student")
            val edit = settings.edit()
            pinKeys.forEach { edit.remove(it) }
            edit.commit()
        }
    }

    @Test fun realDeviceStudentModeCapsDemoAndBlocksDemoOverrides() {
        vault.remove(name)
        val pinVault = LoginVault(app, "student-pin-v1")
        val pinKeys = listOf("pinFailures", "pinUntil", "pinBoot", "pinElapsedUntil")
        check(!pinVault.contains("student") && pinKeys.none { settings.contains(it) })
        pinVault.save("student", "98765")
        settings.edit().putBoolean("student", true)
            .putStringSet("studentPermissions", setOf(StudentPermission.RATE.name)).commit()
        try {
            val model = load()
            instrumentation.runOnMainSync { model.demoMode() }
            assertTrue(model.sample)
            assertTrue(model.deviceLocked)
            val appearance = model.appearance
            instrumentation.runOnMainSync {
                model.chooseAppearance(if (appearance == Appearance.DARK) Appearance.LIGHT else Appearance.DARK)
            }
            assertEquals(appearance, model.appearance)
            assertTrue(model.student)
            assertEquals(setOf(StudentPermission.RATE), model.permissions)
            assertFalse(model.showPrices)
            assertFalse(model.allows(StudentPermission.BALANCE))
            assertFalse(model.allows(StudentPermission.THEME))

            var pinError: String? = null
            var closed = false
            instrumentation.runOnMainSync {
                model.savePermissions(StudentPermission.entries.toSet())
                model.disableStudentMode { closed = true }
                model.verifyStudentPin("98765", "", true) { pinError = it }
                model.switchDemoAccount(DemoAccount.BEN)
                model.switchDemoAccountUnlocked(DemoAccount.BEN)
                model.resetDemo()
            }
            assertNotNull(pinError)
            assertFalse(closed)
            assertTrue(model.student)
            assertEquals(setOf(StudentPermission.RATE), model.permissions)
            assertEquals(DemoAccount.MIA, model.demoAccount)

            var changeError: String? = null
            instrumentation.runOnMainSync {
                model.changeStudentPin("98765", "11111", "11111") { changeError = it }
            }
            assertNotNull(changeError)

            instrumentation.runOnMainSync { model.exitDemo() }
            assertTrue(model.student)
            assertEquals(setOf(StudentPermission.RATE), model.permissions)
            assertEquals("98765", pinVault.password("student"))
            assertTrue(settings.getBoolean("student", false))
            assertEquals(setOf(StudentPermission.RATE.name), settings.getStringSet("studentPermissions", null))
            assertEquals(0, settings.getInt("pinFailures", 0))
            assertTrue(requests.isEmpty())
        } finally {
            pinVault.remove("student")
            val edit = settings.edit()
            pinKeys.forEach { edit.remove(it) }
            edit.commit()
        }
    }

    @Test fun demoImportResumesWithoutTouchingStoredPlansOrPortal() {
        vault.remove(name)
        settings.edit().putBoolean("student", false).commit()
        val model = load()
        val saved = plans.mapValues { it.value.all.toMap() }
        val originalWidgets = widgets.all.toMap()
        instrumentation.runOnMainSync {
            model.demoMode()
            model.importDemoWeeks(DemoPlan.importStart)
            model.stop = true
        }
        awaitIdle(model)
        assertTrue(model.notice.startsWith("Import angehalten"))
        assertEquals(5, model.dates().size)
        instrumentation.runOnMainSync { model.importDemoWeeks(DemoPlan.importStart) }
        awaitIdle(model)
        assertEquals(6, model.dates().size)
        instrumentation.runOnMainSync {
            model.resetDemo()
            model.importDemoWeeks(DemoPlan.currentStart)
        }
        assertFalse(model.busy)
        assertEquals(4, model.dates().size)
        instrumentation.runOnMainSync { model.exitDemo() }
        assertEquals(saved, plans.mapValues { it.value.all })
        assertEquals(originalWidgets, widgets.all)
        assertTrue(requests.isEmpty())
    }

    @Test fun demoArchiveAndWidgetPreviewNeverRegisterOrAlterRealWidgets() {
        vault.remove(name)
        settings.edit().putBoolean("student", false).commit()
        val accents = app.getSharedPreferences("account-accents", 0)
        val model = load()
        val originalWidgets = widgets.all.toMap()
        val originalAccents = accents.all.toMap()
        try {
            instrumentation.runOnMainSync { model.demoMode() }
            assertTrue(model.sample)
            assertEquals(4, model.dates().size)
            assertEquals(DemoPlan.currentStart.toString(), model.week?.start)
            assertEquals(listOf(DemoAccount.MIA, DemoAccount.BEN), model.demoWidgetAccounts())

            val archiveWeeks = model.dates().filter(DemoPlan::isArchive)
            assertEquals(2, archiveWeeks.size)
            val older = archiveWeeks.first()
            instrumentation.runOnMainSync { model.openArchive(older) }
            assertEquals(older.toString(), model.week?.start)
            assertNull(model.week?.balance)
            assertTrue(model.week!!.meals.any { it.delivered })
            assertTrue(model.week!!.meals.all { model.allowedAction(it) == null })
            val miaArchiveOrders = model.week!!.meals.filter { it.booked }.map { it.date to it.line }

            instrumentation.runOnMainSync { model.switchDemoAccount(DemoAccount.BEN) }
            assertEquals(older.toString(), model.week?.start)
            assertNull(model.week?.balance)
            assertNotEquals(miaArchiveOrders, model.week!!.meals.filter { it.booked }.map { it.date to it.line })

            instrumentation.runOnMainSync {
                model.switchDemoAccount(DemoAccount.MIA)
                model.load(DemoPlan.currentStart)
            }
            val wedMeal = model.week!!.day(DemoPlan.widgetDate.toString()).single { it.booked }
            val thuMeal = model.week!!.day(DemoPlan.widgetDate.plusDays(1).toString()).first()
            instrumentation.runOnMainSync {
                model.put("icon:${wedMeal.key}", "pizza")
                model.confirm = thuMeal
                model.submit()
            }
            val miaWidgets = model.demoWidgetDays(DemoAccount.MIA, wide = true)
            assertEquals("pizza", miaWidgets.getValue(DemoPlan.widgetDate).icon)
            assertTrue(miaWidgets.getValue(DemoPlan.widgetDate.plusDays(1)).booked)
            assertTrue(miaWidgets.values.none { it.toString().contains("€") })
            assertNotEquals("pizza", model.demoWidgetDays(DemoAccount.BEN, wide = false).getValue(DemoPlan.widgetDate).icon)

            var pinError: String? = "unset"
            instrumentation.runOnMainSync {
                model.savePermissions(setOf(StudentPermission.PRICES, StudentPermission.BALANCE))
                model.verifyStudentPin("12345", "12345", false) { pinError = it }
            }
            assertNull(pinError)
            assertEquals(listOf(DemoAccount.MIA), model.demoWidgetAccounts())
            assertTrue(model.demoWidgetDays(DemoAccount.BEN, wide = true).isEmpty())
            assertTrue(model.demoWidgetDays(DemoAccount.MIA, wide = true).values.none { it.toString().contains("€") })

            instrumentation.runOnMainSync {
                model.importFrom(older.minusWeeks(4))
                model.importDemoWeeks(DemoPlan.importStart)
            }
            awaitIdle(model)
            assertEquals(4, model.dates().size)

            instrumentation.runOnMainSync { model.exitDemo() }
            assertFalse(model.sample)
            assertTrue(model.demoWidgetAccounts().isEmpty())
            assertTrue(model.demoWidgetDays(DemoAccount.MIA, wide = true).isEmpty())
            assertEquals(originalWidgets, widgets.all)
            assertEquals(originalAccents, accents.all)
            assertEquals(a, app.widgetAccount(201))
            assertEquals(b, app.widgetAccount(202))
            assertTrue(requests.isEmpty())
        } finally {
            app.releaseAccent(a, false)
            app.releaseAccent(b, false)
        }
    }

    @Test fun exampleWidgetOpensDemoOnFreshInstallAndRespectsStudentModeInsideDemo() {
        vault.remove(name)
        settings.edit().remove("last").remove("student").commit()
        widgets.edit().remove("accounts")
            .putString("id:201", "example:BEN")
            .putString("id:202", "example:MIA").commit()
        val model = load()
        assertTrue(model.loginScreen)
        assertEquals(DemoAccount.BEN, app.exampleWidget(201))
        runBlocking(Dispatchers.Main) { model.openWidget(201) }
        assertTrue(model.sample)
        assertEquals(DemoAccount.BEN, model.demoAccount)
        assertNull(model.reconfigureWidget)
        assertTrue(requests.isEmpty())

        val demoMeal = model.week!!.day(DemoPlan.widgetDate.toString()).first()
        runBlocking(Dispatchers.Main) {
            model.confirm = demoMeal
            model.openWidget(202)
        }
        assertEquals(DemoAccount.MIA, model.demoAccount)
        assertNull(model.confirm)
        assertNull(model.reconfigureWidget)

        var pinError: String? = "unset"
        runBlocking(Dispatchers.Main) {
            model.verifyStudentPin("12345", "12345", false) { pinError = it }
        }
        assertNull(pinError)
        assertTrue(model.student)
        runBlocking(Dispatchers.Main) { model.openWidget(201) }
        assertEquals(DemoAccount.MIA, model.demoAccount)
        assertTrue(model.student)
        assertNull(model.confirm)
        assertTrue(requests.isEmpty())
    }

    @Test fun exampleWidgetPromptsReconfigureOnStoredOfflinePlanAfterColdStart() {
        settings.edit().remove("student").commit()
        vault.remove(name)
        widgets.edit().putString("id:201", "example:BEN").commit()
        PlanStore(app, a).save(Week(start.toString(), listOf(Meal(firstDay.toString(), "1", "Offline-Gericht", true))))
        val model = load()
        assertFalse(model.loginScreen)
        assertNull(app.exampleWidget(201))
        assertTrue(app.reconfigurableExampleWidget(201))

        runBlocking(Dispatchers.Main) { model.openWidget(201) }
        assertTrue(requests.isEmpty())
        assertFalse(model.sample)
        assertEquals(201, model.reconfigureWidget)
        assertTrue(model.notice.isNotBlank())
        assertNull(model.confirm)

        instrumentation.runOnMainSync { model.dismissWidgetReconfigure(clearNotice = true) }
        assertNull(model.reconfigureWidget)
        assertEquals("Offline-Gericht", model.week?.meals?.single()?.title)
    }

    @Test fun exampleWidgetClearsPendingOrderChangeAndCancelConfirmationsAndPreservesSession() {
        settings.edit().remove("student").commit()
        widgets.edit().putString("id:201", "example:MIA").commit()
        val multiActionPlan = """{"orderPlaceholder":[
            {"serviceDay":"$firstDay","menuLine":"MENU_1","menuName":"Essen Gebucht","mealType":"LUNCH",
             "orderPlaced":true,"quantity":1,"disableRemoval":false,"disableOrdering":false},
            {"serviceDay":"$firstDay","menuLine":"MENU_2","menuName":"Essen Alternative","mealType":"LUNCH",
             "orderPlaced":false,"quantity":0,"disableRemoval":false,"disableOrdering":false},
            {"serviceDay":"${firstDay.plusDays(1)}","menuLine":"MENU_1","menuName":"Essen Offen","mealType":"LUNCH",
             "orderPlaced":false,"quantity":0,"disableRemoval":false,"disableOrdering":false}
        ]}"""
        respond(auth)
        respond(multiActionPlan)
        val model = load()
        assertTrue(model.live)
        assertNull(app.exampleWidget(201))
        assertTrue(app.reconfigurableExampleWidget(201))

        val day0 = model.week!!.day(firstDay.toString())
        val cancelTarget = day0.single { it.line == "MENU_1" }
        val changeTarget = day0.single { it.line == "MENU_2" }
        val orderTarget = model.week!!.day(firstDay.plusDays(1).toString()).single()
        assertEquals(BookingAction.CANCEL, model.allowedAction(cancelTarget))
        assertEquals(BookingAction.CHANGE, model.allowedAction(changeTarget))
        assertEquals(BookingAction.ORDER, model.allowedAction(orderTarget))

        val before = requests.size
        for ((target, expected) in listOf(
            orderTarget to BookingAction.ORDER,
            changeTarget to BookingAction.CHANGE,
            cancelTarget to BookingAction.CANCEL
        )) {
            assertEquals(expected, model.allowedAction(target))
            runBlocking(Dispatchers.Main) {
                model.confirm = target
                model.openWidget(201)
            }
            assertNull("Confirmation must be cleared for $expected", model.confirm)
            assertEquals(201, model.reconfigureWidget)
            assertTrue(model.notice.isNotBlank())
            assertNull("No live action may remain confirmable while reconfigure prompt is open", model.allowedAction(target))
            assertTrue(model.online)
            assertEquals(name, model.user)
            instrumentation.runOnMainSync {
                model.confirm = target
                model.submit()
            }
            assertEquals(before, requests.size)
            assertTrue(requests.none { it.contains("_order/") })
            instrumentation.runOnMainSync { model.dismissWidgetReconfigure(clearNotice = true) }
        }
        assertTrue(model.live)
        assertEquals(name, model.user)
        assertEquals(BookingAction.CANCEL, model.allowedAction(cancelTarget))
    }

    @Test fun exampleWidgetIsBlockedInDeviceStudentModeAndClearsPendingConfirmation() {
        widgets.edit().putString("id:201", "example:BEN").commit()
        respond(auth)
        respond(plan())
        val model = load()
        assertNull(app.exampleWidget(201))
        assertNull(app.widgetAccount(201))
        assertFalse(app.reconfigurableExampleWidget(201))

        instrumentation.runOnMainSync { model.savePermissions(setOf(StudentPermission.CANCEL)) }
        awaitIdle(model)
        val target = model.week!!.day(firstDay.toString()).single()
        assertEquals(BookingAction.CANCEL, model.allowedAction(target))

        val before = requests.size
        runBlocking(Dispatchers.Main) {
            model.confirm = target
            model.lockStudentAccess()
            model.openWidget(201)
        }
        assertNull(model.confirm)
        assertNull(model.reconfigureWidget)
        assertTrue(model.student)
        assertFalse(model.sample)
        assertEquals(a, model.account)
        assertEquals(before, requests.size)
        assertTrue(requests.none { it.contains("_order/") })
    }

    @Test fun failedLogoutSelectionWriteKeepsOfflinePlanAndWidgetsLockedUntilRecovery() {
        // Leave the previous setting on disk, as after a process restart.
        val unavailable = object : SharedPreferences by settings {
            override fun edit(): SharedPreferences.Editor {
                val real = settings.edit()
                return object : SharedPreferences.Editor by real {
                    override fun commit() = false
                }
            }
        }
        respond(auth)
        respond(plan())
        val model = load(unavailable)
        val saved = requireNotNull(model.week)
        instrumentation.runOnMainSync { model.logout(erase = false) }
        awaitIdle(model)
        assertFalse(model.active)
        assertFalse(vault.contains(name))
        assertTrue(model.notice.contains("Abmeldung"))
        assertEquals(a, settings.getString("last", null))
        assertEquals(a, vault.pendingLogout)
        assertNull(app.widgetAccount(201))

        val failedRestart = load(unavailable)
        assertTrue(failedRestart.loginScreen)
        assertNull(failedRestart.week)
        runBlocking(Dispatchers.Main) { failedRestart.openWidget(201) }
        assertFalse(failedRestart.active)
        assertNull(app.widgetAccount(201))

        val restored = load()
        assertTrue(restored.loginScreen)
        assertNull(restored.week)
        assertNull(vault.pendingLogout)
        assertFalse(settings.contains("last"))
        assertNull(app.widgetAccount(201))
        assertEquals(saved, PlanStore(app, a).week(start))
        assertEquals(2, requests.size)

        respond(auth)
        respond(plan())
        instrumentation.runOnMainSync { restored.login(name, "synthetic", false) }
        awaitIdle(restored)
        assertTrue(restored.live)
        assertEquals(a, app.widgetAccount(201))
    }

    @Test fun interruptedLogoutOfAllAccountsBlocksWidgetsAndPreservesArchives() {
        settings.edit().putBoolean("student", false).commit()
        val saved = Week(start.toString(), listOf(Meal(firstDay.toString(), "1", "Beispiel", true)))
        for (id in listOf(a, b)) assertTrue(PlanStore(app, id).save(saved))
        vault.save("synthetic-b", "test")
        assertTrue(vault.beginLogout(a, all = true))
        assertNull(app.widgetAccount(201))
        assertNull(app.widgetAccount(202))
        val restored = load()
        assertTrue(restored.users.isEmpty())
        assertNull(restored.week)
        assertTrue(restored.loginScreen)
        assertTrue(entries.all.isEmpty())
        assertNull(app.widgetAccount(201))
        assertNull(app.widgetAccount(202))
        for (id in listOf(a, b)) assertEquals(saved, PlanStore(app, id).week(start))
        assertTrue(requests.isEmpty())
    }

    @Test fun logoutWithoutSavedPasswordErasesOnlyTheSelectedArchive() {
        settings.edit().putBoolean("student", false).commit()
        vault.remove(name)
        val saved = Week(start.toString(), listOf(Meal(firstDay.toString(), "1", "Beispiel", true)))
        for (id in listOf(a, b)) assertTrue(PlanStore(app, id).save(saved))
        val model = load()
        assertFalse(model.remembered)
        instrumentation.runOnMainSync { model.logout(erase = true) }
        awaitIdle(model)
        assertFalse(model.active)
        assertNull(vault.pendingLogout)
        assertFalse(settings.contains("last"))
        assertNull(app.widgetAccount(201))
        assertEquals(b, app.widgetAccount(202))
        assertNull(PlanStore(app, a).week(start))
        assertEquals(saved, PlanStore(app, b).week(start))
        assertNull(load().week)
        assertTrue(requests.isEmpty())
    }

    @Test fun failedAccountSelectionPreservesPreviousPlanAndWidget() {
        settings.edit().putBoolean("student", false).commit()
        respond(auth)
        respond(plan())
        val model = load(FailedWrites(settings))
        val shown = requireNotNull(model.week)
        runBlocking(Dispatchers.Main) { model.openWidget(202) }
        assertEquals(name, model.user)
        assertEquals(a, model.account)
        assertEquals(shown, model.week)
        assertEquals(a, settings.getString("last", null))
        assertEquals(a, app.widgetAccount(201))
        assertTrue(model.notice.contains("Kontowechsel"))
    }

    @Test fun studentLabelsHideLoginWithAliasWithoutAliasAndOffline() {
        val store = PlanStore(app, a)
        store.put("alias", "Beispiel")
        respond(auth)
        respond(plan())
        val model = load()
        assertTrue(model.student)
        assertEquals("Beispiel", model.headerName)
        assertEquals(model.headerName, model.accountLabel)
        PlanStore(app, b).put("alias", "Beispiel")
        val other = runBlocking { model.switchBadge("synthetic-b") }
        assertEquals("Beispiel · " + b.take(6).uppercase(), other.label)
        instrumentation.runOnMainSync { model.saveAlias("") }
        assertEquals("Konto " + a.take(6).uppercase(), model.accountLabel)
        assertEquals(model.headerName, model.accountLabel)
        instrumentation.runOnMainSync { model.saveAlias(name) }
        runBlocking(PlanStore.io) { }
        assertFalse(name in model.accountLabel)
        vault.remove(name)
        val offline = load()
        assertFalse(offline.online)
        assertFalse(name in offline.accountLabel)
        settings.edit().putBoolean("student", false).commit()
        store.put("alias", "Beispiel")
        vault.save(name, "synthetic")
        respond(auth)
        respond(plan())
        val parent = load()
        assertEquals("Beispiel · $name", parent.accountLabel)
        assertEquals("Beispiel", parent.headerName)
    }

    @Test fun confirmedPriceChangeRespectsParentAndStudentVisibilityWithoutRepeatingOrder() {
        fun priced(booked: Boolean, price: String) = plan(booked, false)
            .replaceFirst("\"menuName\"", "\"menuPrice\":$price,\"menuName\"")
        for (student in listOf(true, false)) for (visible in listOf(true, false)) {
            val rights = mutableSetOf(StudentPermission.ORDER.name)
            if (student && visible) rights.add(StudentPermission.PRICES.name)
            settings.edit().putBoolean("student", student).putStringSet("studentPermissions", rights).commit()
            PlanStore(app, a).put("prices", (student != visible).toString())
            respond(auth)
            respond(priced(false, "3.50"))
            val model = load()
            assertEquals(visible, model.showPrices)
            val target = model.week!!.meals.single()
            val oldCount = requests.size
            respond(priced(false, "3.50"))
            respond()
            respond(priced(true, "4.00"))
            instrumentation.runOnMainSync {
                model.requestBooking(target, BookingAction.ORDER)
                model.submit()
            }
            awaitIdle(model)
            assertEquals(1, requests.drop(oldCount).count { it.startsWith("/place_order/") })
            assertTrue(model.week!!.meals.single().booked)
            assertEquals("4,00 €", model.week!!.meals.single().price)
            if (visible) {
                assertTrue(model.notice.startsWith(ChangeStatus.VERIFIED.message))
                assertTrue("Menüpreis" in model.notice)
                assertNull(model.bookingConfirmation)
            } else {
                assertEquals("", model.notice)
                assertEquals(ChangeStatus.VERIFIED.message, model.bookingConfirmation?.message)
            }
        }
    }
}
