package org.mensaplan.app

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.io.IOException
import java.time.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first

class PlanModel internal constructor(
    app: Application, private val sessions: Sessions,
    private val settings: SharedPreferences = app.getSharedPreferences("settings", Context.MODE_PRIVATE),
    private val vault: LoginVault = LoginVault(app)
) : AndroidViewModel(app) {
    constructor(app: Application) : this(app, Sessions())

    private val context = app
    private var demoPlans = emptyMap<DemoAccount, DemoPlan>()
    private var demo by mutableStateOf<DemoPlan?>(null)
    private var demoStudent by mutableStateOf<DemoStudent?>(null)
    internal val demoAccount get() = demo?.account
    val remembered get() = account?.let(vault::containsId) == true
    private class RemovalFailed : Exception()
    private class SelectionFailed : Exception()

    private suspend fun removeLogin(id: String) {
        val removed = withContext(Dispatchers.IO) { vault.removeId(id) }
        if (!removed) throw RemovalFailed()
    }

    // Keep the barrier until both stores agree. Retrying local cleanup never
    // contacts the portal and never erases an archive.
    private suspend fun finishPendingLogout(): Boolean {
        val finished = withContext(Dispatchers.IO) {
            val id = vault.pendingLogout ?: return@withContext true
            val selectionCleared = settings.saveLastAccount(null)
            val widgetsCleared = context.removeWidgetAccount(id, id == ALL_ACCOUNTS)
            selectionCleared && widgetsCleared && vault.finishLogout()
        }
        if (!finished) notice = "Abmeldung noch nicht vollständig gespeichert. Bitte Speicherplatz prüfen und die App erneut öffnen."
        return finished
    }

    fun forget() = runTask {
        removeLogin(account ?: return@runTask)
        if (user.isEmpty()) online = false
        notice = "Automatische Anmeldung für dieses Konto deaktiviert."
    }
    private suspend fun read(start: LocalDate): Week {
        // A locked Keystore may have prevented restoration at startup.
        if (user.isEmpty()) {
            val id = requireNotNull(account)
            val name = withContext(Dispatchers.IO) { vault.username(id) }
            sessions.restore(name)
            user = name
        }
        val name = user
        return try {
            withContext(Dispatchers.IO) { sessions.read(name, start) { vault.password(name) } }
        } catch (rejected: CredentialsRejected) {
            // Only a rejected automatic login invalidates this saved password.
            sessions.remove(name)
            withContext(Dispatchers.IO) { context.removeWidgetAccount(accountId(name), false) }
            online = false
            refreshed = false
            removeLogin(accountId(name))
            throw rejected
        }
    }
    var user by mutableStateOf("")
        private set
    val users get() = sessions.users
    private val portal get() = sessions.client(user)
    private val pins = LoginVault(app, "student-pin-v1")
    private var deviceStudent by mutableStateOf(settings.getBoolean("student", false))
    internal val deviceLocked get() = deviceStudent
    internal val student get() = deviceStudent || (demoStudent?.active == true)
    internal var accessGeneration by mutableIntStateOf(0)
        private set
    internal var demoReset by mutableIntStateOf(0)
        private set

    private var devicePermissions by mutableStateOf(
        settings.getStringSet("studentPermissions", null)?.let { names ->
            StudentPermission.entries.filterTo(mutableSetOf()) { it.name in names }
        } ?: defaultPermissions
    )
    internal val permissions get() =
        if (sample && !deviceStudent) demoStudent?.permissions ?: defaultPermissions else devicePermissions

    private val access by derivedStateOf { PlanAccess(student, permissions) }
    internal val directBooking get() = access.directBooking(preference("directBooking"))
    internal val showPrices get() = access.showPrices(preference("prices") == "true")

    internal fun allows(permission: StudentPermission) = access.allows(permission)

    // Only called from the PIN-protected account or demo sheet.
    internal fun savePermissions(value: Set<StudentPermission>, saved: () -> Unit = {}) {
        if (sample) {
            if (busy || deviceStudent) return
            val guard = demoStudent ?: return
            guard.savePermissions(value)
            confirm = null
            icons = null
            notice = ""
            saved()
            return
        }
        runTask {
            val rights = value.toSet()
            if (withContext(Dispatchers.IO) { settings.saveRights(rights) }) {
                devicePermissions = rights
                confirm = null
                icons = null
                saved()
            } else {
                notice = "Rechte konnten nicht gespeichert werden."
            }
        }
    }

    private fun availableAction(source: Week, target: Meal): BookingAction? {
        if (reconfigureWidget != null) return null
        demo?.let { return it.action(source, target, access) }
        if (!online) return null
        return access.action(source, target)
    }

    internal fun allowedAction(target: Meal): BookingAction? {
        if (!sample && !refreshed) return null
        return availableAction(week ?: return null, target)
    }

    // A preview or refresh keeps the actual timestamp in the same two-line layout.
    // Only the final result determines whether we need the saved-data label.
    internal fun compactWeekTime(start: LocalDate, active: Boolean): Boolean {
        if (sample) return !DemoPlan.isArchive(start)
        return online && (!active || loadingWeek != null || live)
    }

    // A cached page can predict button size, never authorize a booking.
    internal fun actionPlaceholder(source: Week, target: Meal, active: Boolean): BookingAction? {
        if (active && loadingWeek != source.start) return null
        return availableAction(source, target)
    }

    internal fun lockStudentAccess() {
        if (student) accessGeneration++
    }

    internal val hasPin get() =
        if (sample && !deviceStudent) demoStudent?.hasPin == true else deviceStudent || pins.contains("student")

    private var deviceAttempts by mutableStateOf(PinAttempts())
    internal val attempts get() =
        if (sample && !deviceStudent) demoStudent?.attempts ?: PinAttempts() else deviceAttempts
    private val boot by lazy { Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1) }

    private fun persistAttempts(state: PinAttempts): Boolean {
        val remaining = (state.until - SystemClock.elapsedRealtime()).coerceIn(0L, state.duration)
        return settings.commitResult {
            putInt("pinFailures", state.failures)
            putInt("pinBoot", boot)
            putLong("pinElapsedUntil", state.until)
            putLong("pinUntil", if (remaining > 0) System.currentTimeMillis() + remaining else 0L)
        }
    }

    private suspend fun restoreAttempts() {
        deviceAttempts = withContext(Dispatchers.IO) {
            val stored = PinAttempts(settings.getInt("pinFailures", 0), settings.getLong("pinElapsedUntil", 0L))
            val sameBoot = boot >= 0 && settings.getInt("pinBoot", -1) == boot
            val state = stored.restore(sameBoot, SystemClock.elapsedRealtime(),
                System.currentTimeMillis(), settings.getLong("pinUntil", 0L))
            if (!sameBoot && state.failures > 0) persistAttempts(state)
            state
        }
    }

    private suspend fun verifyExistingPin(pin: String): String? {
        val (next, error) = withContext(Dispatchers.IO) {
            deviceAttempts.verify(pin, SystemClock.elapsedRealtime()) {
                try { pins.password("student") } catch (_: VaultUnavailable) { null }
            }
        }
        if (next != deviceAttempts) {
            deviceAttempts = next
            if (!withContext(Dispatchers.IO) { persistAttempts(next) })
                return "PIN-Versuche konnten nicht gespeichert werden."
        }
        return error
    }

    internal fun verifyStudentPin(pin: String, confirmation: String, accountAccess: Boolean, done: (String?) -> Unit) {
        if (sample) {
            if (busy) return
            if (deviceStudent) return done("Geräte-Schülermodus ist aktiv.")
            val guard = demoStudent ?: return done("Bitte das Demo-Menü erneut öffnen.")
            val generation = accessGeneration
            val error = guard.verifyPin(pin, confirmation, accountAccess, SystemClock.elapsedRealtime())
            if (error == null && !accountAccess) {
                confirm = null
                icons = null
                notice = ""
            }
            if (generation == accessGeneration) done(error)
            return
        }
        runTask {
            val generation = accessGeneration
            val configured = accountAccess || hasPin
            if (deviceStudent != accountAccess) return@runTask done("Bitte das Kontomenü erneut öffnen.")
            val validation = if (configured) verifyExistingPin(pin) else checkPin(pin, confirmation, false, null)
            val error = if (validation != null || accountAccess) validation else withContext(Dispatchers.IO) {
                try {
                    if (!configured) pins.save("student", pin)
                    check(settings.saveStudentMode(true))
                    null
                } catch (_: Exception) {
                    "Schülermodus konnte nicht gespeichert werden."
                }
            }
            if (error == null && !accountAccess) {
                confirm = null
                icons = null
                reconfigureWidget = null
                deviceStudent = true
            }
            if (generation == accessGeneration) done(error)
        }
    }

    internal fun changeStudentPin(current: String, replacement: String, confirmation: String,
                                  done: (String?) -> Unit) {
        if (sample) {
            if (busy) return
            if (deviceStudent) return done("Geräte-Schülermodus ist aktiv.")
            val guard = demoStudent ?: return done("Bitte das Demo-Menü erneut öffnen.")
            val generation = accessGeneration
            val error = guard.changePin(current, replacement, confirmation, SystemClock.elapsedRealtime())
            if (error == null) notice = "Demo-PIN geändert."
            if (generation == accessGeneration) done(error)
            return
        }
        runTask {
            val generation = accessGeneration
            val error = verifyExistingPin(current)
                ?: checkReplacement(current, replacement, confirmation)
                ?: withContext(Dispatchers.IO) {
                    try {
                        pins.save("student", replacement)
                        null
                    } catch (_: Exception) {
                        "Die neue PIN konnte nicht gespeichert werden."
                    }
                }
            if (error == null) notice = "PIN geändert."
            if (generation == accessGeneration) done(error)
        }
    }

    // The account or demo sheet is only composed after PIN verification while student mode is on.
    internal fun disableStudentMode(close: () -> Unit) {
        if (sample) {
            if (busy || deviceStudent) return
            val guard = demoStudent ?: return
            if (!guard.active) return
            guard.disable()
            notice = ""
            close()
            return
        }
        runTask {
            if (!deviceStudent) return@runTask
            if (withContext(Dispatchers.IO) { settings.saveStudentMode(false) }) {
                deviceStudent = false
                close()
            } else {
                notice = "Schülermodus konnte nicht deaktiviert werden."
            }
        }
    }

    private var deviceAppearance by mutableStateOf(Appearance.entries.firstOrNull {
        it.name == settings.getString("appearance", null)
    } ?: Appearance.SYSTEM)
    private var demoAppearance by mutableStateOf<Appearance?>(null)
    internal val appearance get() = demoAppearance ?: deviceAppearance

    internal fun chooseAppearance(value: Appearance) {
        if (busy || !allows(StudentPermission.THEME)) return
        if (sample) {
            demoAppearance = value
            return
        }
        runTask {
            if (withContext(Dispatchers.IO) { settings.saveAppearance(value) }) {
                deviceAppearance = value
            } else {
                notice = "Erscheinungsbild konnte nicht gespeichert werden."
            }
        }
    }

    private class ActivePlan(val store: PlanStore, index: PlanStore.Index, accent: AccountAccent) {
        var accent by mutableStateOf(accent)
        var dates by mutableStateOf(index.dates)
        val preferences = index.preferences
        @Volatile var closed = false
        @Volatile var erased = false
    }

    private data class LoadedPlan(val store: PlanStore, val index: PlanStore.Index, val accent: AccountAccent, val week: Week?)

    private var plan by mutableStateOf<ActivePlan?>(null)
    internal val accent get() = demoAccount?.accent ?: plan?.accent ?: AccountAccent.DENIM
    internal val account get() = plan?.store?.id
    val headerName: String get() {
        demoAccount?.let { return it.label }
        if (student) return accountLabel
        return sessions.displayName(user, preference("alias")).ifBlank { accountLabel }
    }
    val accountLabel: String get() {
        demoAccount?.let { return "${it.label} · Offline-Demo" }
        val alias = sessions.displayName(user, preference("alias"))
        if (student) return studentAccountLabel(alias, account.orEmpty())
        val id = user.ifEmpty { "Offline · " + account.orEmpty().take(6).uppercase() }
        return if (alias.isBlank()) id else "$alias · $id"
    }
    internal suspend fun switchBadge(name: String): AccountBadge {
        val id = accountId(name)
        val (alias, accent) = withContext(PlanStore.io) {
            PlanStore(context, id).preference("alias") to context.accountAccent(id)
        }
        val label = sessions.displayName(name, alias)
        if (student) return AccountBadge(studentAccountLabel(label, id, distinguish = true), accent)
        return AccountBadge(if (label.isBlank()) name else "$label · $name", accent)
    }
    val sample get() = demo != null
    val active get() = account != null
    var online by mutableStateOf(false)
        private set
    var week by mutableStateOf<Week?>(null)
        private set
    private var loadingWeek by mutableStateOf<String?>(null)
    private var refreshed by mutableStateOf(false)
    val live get() = refreshed && week?.complete == true
    var busy by mutableStateOf(false)
        private set
    // A new instance restarts the snackbar even for two identical bookings.
    internal class BookingConfirmation(val message: String)
    internal var bookingConfirmation by mutableStateOf<BookingConfirmation?>(null)
        private set

    private var persistentNotice by mutableStateOf("")
    var notice: String
        get() = persistentNotice
        set(value) {
            bookingConfirmation = null
            persistentNotice = value
        }

    internal fun dismissConfirmation(shown: BookingConfirmation) {
        if (bookingConfirmation === shown) bookingConfirmation = null
    }

    var setup by mutableStateOf(false)
    var progress by mutableStateOf("")
    var stop by mutableStateOf(false)
    var revision by mutableIntStateOf(0)
    var confirm by mutableStateOf<Meal?>(null)
    var icons by mutableStateOf<Meal?>(null)
    internal var reconfigureWidget by mutableStateOf<Int?>(null)
        private set
    var loginScreen by mutableStateOf(true)

    internal fun dismissWidgetReconfigure(clearNotice: Boolean = false) {
        reconfigureWidget = null
        if (clearNotice) notice = ""
    }
    val first get() = preference("first").ifEmpty { defaultArchiveStart(today()).toString() }
    private val current get() = monday(today())

    init {
        runTask {
            restoreAttempts()
            if (!finishPendingLogout()) return@runTask
            val id = settings.getString("last", null)
            val start = initialWeek(today())
            if (id != null) {
                select(id, start)
                context.registerWidgetAccount(id)
            }
            val names = withContext(Dispatchers.IO) { vault.restore() }
            names.forEach {
                sessions.restore(it)
                context.registerWidgetAccount(accountId(it))
            }
            val last = names.find { accountId(it) == id }
            if (last != null) activate(last, start)
            else if (remembered) {
                // Allow a retry for this account, never fall back to another login.
                online = true
                loginScreen = false
                throw VaultUnavailable()
            }
        }
    }

    // Publish the account, its preferences and its cached week together. An
    // asynchronous load must never pair a new account with the previous plan.
    private suspend fun select(id: String, start: LocalDate) {
        val loaded = withContext(PlanStore.io) {
            val store = PlanStore(context, id)
            val index = store.index()
            val week = store.week(start) ?: index.dates.lastOrNull()?.let(store::week)
            LoadedPlan(store, index, context.accountAccent(id), week)
        }
        val switching = settings.getString("last", null) != id
        if (switching && !withContext(Dispatchers.IO) { settings.saveLastAccount(id) })
            throw SelectionFailed()
        plan = ActivePlan(loaded.store, loaded.index, loaded.accent)
        week = loaded.week
        user = ""
        refreshed = false
        online = false
        confirm = null
        icons = null
        reconfigureWidget = null
        setup = false
        loginScreen = loaded.week == null
        if (switching && deviceStudent) context.refreshWidgets()
    }

    internal suspend fun cached(start: LocalDate): Week? {
        demo?.let { return it.week(start) }
        val store = plan?.store ?: return null
        return withContext(PlanStore.io) { store.week(start) }
    }

    fun dates() = demo?.dates ?: plan?.dates.orEmpty()

    private suspend fun save(value: Week) {
        val selected = requireNotNull(plan)
        val saved = withContext(PlanStore.io) { selected.store.save(value) }
        // Keep the latest portal result visible even if the device is out of space.
        week = value
        selected.dates = selected.dates.including(LocalDate.parse(value.start))
        if (!saved) {
            val result = bookingConfirmation?.message ?: notice
            notice = (result + " Wochenplan konnte nicht gespeichert werden.").trim()
        }
    }

    fun preference(key: String): String {
        revision
        return (demo?.preferences ?: plan?.preferences)?.get(key).orEmpty()
    }

    // Only the PIN-protected account sheet can change a student account's alias.
    internal fun saveAlias(value: String) = savePreference("alias", value)

    internal fun chooseAccent(value: AccountAccent) {
        val selected = plan ?: return
        if (student || selected.closed || selected.accent == value) return
        context.saveAccent(selected.store.id, value)
        selected.accent = value
        context.refreshWidgets()
    }

    fun put(key: String, value: String) {
        if (access.allowsPreference(key)) savePreference(key, value)
    }
    private fun savePreference(key: String, value: String) {
        demo?.let {
            it.preferences[key] = value
            revision++
            return
        }
        val selected = plan ?: return
        selected.preferences[key] = value
        revision++
        viewModelScope.launch(PlanStore.io) {
            if (selected.erased) return@launch
            selected.store.put(key, value)
            if (!selected.closed && (key == "alias" || key.startsWith("icon:"))) context.refreshWidgets()
        }
    }

    // Demo actions are synchronous and local. Reject even a late login or
    // account callback from a screen that has already been replaced.
    private fun runTask(block: suspend () -> Unit): Job? {
        if (busy || sample) return null
        busy = true
        confirm = null
        reconfigureWidget = null
        notice = ""
        return viewModelScope.launch {
            try { block() }
            catch (e: CancellationException) { throw e }
            catch (_: RemovalFailed) {
                notice = "Gespeicherte Anmeldung konnte nicht gelöscht werden."
            } catch (_: SelectionFailed) {
                notice = "Kontowechsel konnte nicht gespeichert werden. Bitte Speicherplatz prüfen."
            } catch (_: PlanStore.ImportFailed) {
                notice = "Archiv konnte nicht gespeichert werden. Import angehalten."
            } catch (_: CredentialsRejected) {
                notice = "Anmeldung abgelehnt. Bitte Zugangsdaten prüfen."
            } catch (_: LoginRequired) {
                refreshed = false
                if (!remembered) {
                    sessions.remove(user)
                    online = false
                }
                notice = if (remembered) "Sitzung abgelaufen. Bitte aktualisieren."
                    else "Sitzung abgelaufen. Bitte erneut anmelden."
            } catch (_: VaultUnavailable) {
                refreshed = false
                notice = "Gespeicherte Anmeldung nicht verfügbar. Bitte später aktualisieren."
            } catch (_: PortalError) {
                notice = "meinIBS konnte die Anfrage nicht ausführen. Bitte im Portal prüfen."
            } catch (_: IOException) {
                notice = "meinIBS nicht erreichbar. Verbindung prüfen und erneut laden."
            } catch (_: Exception) {
                notice = "Die Portaldaten sind unvollständig oder ungültig."
            } finally {
                // A background read can renew the login and supply a new guest name.
                revision++
                progress = ""
                loadingWeek = null
                busy = false
                if (!sample) {
                    if (online && user in users) {
                        context.registerWidgetAccount(accountId(user))
                    }
                    context.refreshWidgets()
                }
            }
        }
    }

    fun login(user: String, password: String, rememberLogin: Boolean) = runTask {
        if (!finishPendingLogout()) return@runTask
        val name = user.trim()
        val client = withContext(Dispatchers.IO) { sessions.authenticate(name, password) }
        if (rememberLogin) {
            val stored = withContext(Dispatchers.IO) {
                runCatching { vault.save(name, password) }.isSuccess
            }
            if (!stored) {
                notice = "Anmeldung konnte nicht sicher gespeichert werden."
            }
        } else removeLogin(accountId(name))
        sessions.register(name, client)
        activate(name)
    }

    suspend fun openWidget(id: Int) {
        confirm = null
        icons = null
        reconfigureWidget = null
        accessGeneration++
        snapshotFlow { busy }.first { !it }
        confirm = null
        icons = null
        context.selectedExampleWidget(id)?.let { example ->
            if (deviceStudent) {
                context.refreshWidgets()
                return
            }
            if (sample) {
                if (!student) showDemo(demoPlans.getValue(example), DemoPlan.currentStart)
                else if (example != demoAccount) notice = "Im Schülermodus bleibt das aktive Demokonto ausgewählt."
                return
            }
            if (context.exampleWidget(id) != null && users.isEmpty() && plan == null) {
                demoMode()
                showDemo(demoPlans.getValue(example), DemoPlan.currentStart)
                return
            }
            reconfigureWidget = id
            notice = "Dieses Beispielwidget gehört zu keinem eigenen Konto. Bitte das Widget neu einrichten oder entfernen."
            context.refreshWidgets()
            return
        }
        val target = context.widgetAccount(id) ?: return
        val realAccount = beforeDemo?.plan?.store?.id ?: account
        if (deviceStudent && target != realAccount) return
        val name = users.firstOrNull { accountId(it) == target }
        val start = monday(today())
        if (sample) exitDemo()
        runTask {
            if (!finishPendingLogout()) return@runTask
            if (target != account && name != null) {
                activate(name, start)
            } else {
                if (target != account) select(target, start)
                confirm = null
                icons = null
                if (online || week != null) {
                    loginScreen = false
                    fetch(start)
                }
            }
        }?.join()
    }

    fun switchTo(name: String) = runTask { activate(name) }

    private suspend fun activate(name: String, start: LocalDate = initialWeek(today())) {
        require(name in users)
        val id = accountId(name)
        if (id != account) select(id, start)
        user = name
        confirm = null
        icons = null
        reconfigureWidget = null
        online = true
        loginScreen = false
        setup = !deviceStudent && preference("configured").isEmpty()
        fetch(start)
    }

    private data class OfflinePlan(val plan: ActivePlan?, val week: Week?, val user: String, val online: Boolean)
    private var beforeDemo: OfflinePlan? = null

    fun demoMode() {
        if (busy || sample || sessions.users.isNotEmpty()) return
        beforeDemo = OfflinePlan(plan, week, user, online)
        plan = null
        user = ""
        online = false
        refreshed = false
        setup = false
        reconfigureWidget = null
        confirm = null
        icons = null
        loginScreen = false
        startDemo()
    }

    internal fun demoWidgetAccounts(): List<DemoAccount> =
        if (!sample) emptyList()
        else if (student) listOfNotNull(demoAccount)
        else DemoAccount.entries

    internal fun demoWidgetDays(account: DemoAccount, wide: Boolean): Map<LocalDate, WidgetDay> {
        revision
        if (!sample) return emptyMap()
        if (student && account != demoAccount) return emptyMap()
        return demoPlans[account]?.widgetDays(wide).orEmpty()
    }

    internal fun switchDemoAccount(account: DemoAccount) {
        if (busy || student || !sample || account == demoAccount) return
        val start = week?.start ?: return
        showDemo(demoPlans.getValue(account), LocalDate.parse(start))
    }

    // Only called from the PIN-protected demo sheet while device student mode is off.
    internal fun switchDemoAccountUnlocked(account: DemoAccount) {
        if (busy || deviceStudent || !sample || account == demoAccount) return
        val start = week?.start ?: return
        showDemo(demoPlans.getValue(account), LocalDate.parse(start))
    }

    internal fun resetDemo() {
        if (busy || !sample || deviceStudent) return
        accessGeneration++
        startDemo()
        notice = "Demo zurückgesetzt."
    }

    private fun startDemo() {
        demoReset++
        demoAppearance = null
        demoStudent = DemoStudent()
        demoPlans = DemoAccount.entries.associateWith { DemoPlan(it) }
        val first = demoPlans.getValue(DemoAccount.MIA)
        showDemo(first, DemoPlan.currentStart)
    }

    private fun showDemo(selected: DemoPlan, start: LocalDate) {
        confirm = null
        icons = null
        notice = ""
        demo = selected
        // An older week may only have been imported for the other demo account.
        week = selected.week(start) ?: selected.week(DemoPlan.currentStart)
        revision++
    }

    // A demo is temporary. Keep the saved account and its selected offline week.
    fun exitDemo() {
        if (!sample || busy) return
        val previous = beforeDemo
        beforeDemo = null
        accessGeneration++
        demo = null
        demoStudent = null
        demoAppearance = null
        demoPlans = emptyMap()
        plan = previous?.plan
        user = previous?.user.orEmpty()
        week = previous?.week
        loginScreen = true
        refreshed = false
        online = previous?.online == true
        notice = ""
        confirm = null
        icons = null
        reconfigureWidget = null
        revision++
    }

    fun logout(erase: Boolean, all: Boolean = false) = runTask {
        val currentPlan = plan ?: return@runTask
        val store = currentPlan.store
        if (!withContext(Dispatchers.IO) { vault.beginLogout(store.id, all) }) throw RemovalFailed()
        currentPlan.closed = true
        if (erase) currentPlan.erased = true
        if (all) sessions.clear() else sessions.remove(user)
        user = ""
        plan = null
        week = null
        online = false
        refreshed = false
        loginScreen = true
        notice = ""
        setup = false
        confirm = null
        icons = null
        reconfigureWidget = null
        val finished = finishPendingLogout()
        if (erase && !withContext(PlanStore.io) { store.clear() }) {
            notice = (notice + " Pläne und Bewertungen konnten nicht gelöscht werden.").trim()
            return@runTask
        }
        if (finished) users.firstOrNull()?.let { activate(it) }
    }
    private suspend fun fetch(start: LocalDate) {
        demo?.let {
            week = it.week(start) ?: return
            return
        }
        refreshed = false
        loadingWeek = start.toString()
        val local = week?.takeIf { it.start == start.toString() } ?: cached(start)
        if (local != null) week = local
        if (!online) {
            if (local == null) notice = "Diese Woche ist noch nicht gespeichert."
            return
        }
        val value = read(start)
        val merged = value.refreshed(local)
        if (value.meals.isEmpty() || !merged.complete) notice = "Gespeicherte Daten – aktuelle Angaben fehlen."
        if (merged !== local) save(merged)
        refreshed = value.meals.isNotEmpty()
    }
    fun load(start: LocalDate) {
        demo?.let {
            if (busy) return
            confirm = null
            icons = null
            notice = ""
            week = it.week(start) ?: return
            return
        }
        runTask { fetch(start) }
    }
    fun openArchive(start: LocalDate) {
        demo?.let {
            if (busy) return
            confirm = null
            icons = null
            notice = ""
            refreshed = false
            week = it.week(start) ?: return
            return
        }
        runTask {
            refreshed = false
            week = cached(start)
        }
    }
    fun skip() {
        setup = false
        put("configured", "yes")
    }

    internal fun importDemoWeeks(first: LocalDate) {
        val selected = demo ?: return
        if (busy || student || first !in DemoPlan.importDates || first in selected.dates) return
        busy = true
        stop = false
        notice = ""
        viewModelScope.launch {
            try {
                val added = selected.importExamples(first, stopped = { stop }) { done, total ->
                    progress = "Demo-Archiv · Woche $done von $total"
                    delay(1600) // Simulate loading one week. Finish the current week when paused.
                }
                val status = if (stop && first !in selected.dates) "Import angehalten." else "Import abgeschlossen."
                notice = "$status $added " + (if (added == 1) "Beispielwoche" else "Beispielwochen") + " hinzugefügt."
            } finally {
                progress = ""
                stop = false
                busy = false
            }
        }
    }

    fun importFrom(date: LocalDate) = runTask {
        val selected = plan ?: return@runTask
        if (sample || student || !online) return@runTask
        setup = false
        put("first", date.toString())
        stop = false
        val added = importArchive(date, current,
            stopped = { stop },
            completed = { preference("done:$it") == date.toString() },
            read = { read(it) },
            progress = { done, total -> progress = "Archiv · $done von $total Wochen" },
            persist = { start, data ->
                val updated = withContext(PlanStore.io) { selected.store.importWeek(start, data, date) }
                if (updated != null) {
                    selected.dates = selected.dates.including(start)
                    if (week?.start == updated.start) {
                        refreshed = false
                        week = updated
                    }
                }
                selected.preferences["done:$start"] = date.toString()
                delay(200)
            })
        if (!stop) skip()
        notice = (if (stop) "Import angehalten." else "Import abgeschlossen.") +
            " $added Wochen gespeichert."
    }

    internal fun requestBooking(target: Meal, action: BookingAction) {
        if (busy || confirm != null || allowedAction(target) != action) return
        if (directBooking) submitBooking(target) else confirm = target
    }

    fun submit() {
        val target = confirm ?: return
        confirm = null
        submitBooking(target)
    }

    private fun submitBooking(target: Meal) {
        val shown = week ?: return
        if (busy || reconfigureWidget != null) return
        demo?.let {
            week = it.submit(shown, target, access) ?: return
            notice = ""
            bookingConfirmation = BookingConfirmation("Demo · Buchung aktualisiert")
            revision++
            return
        }
        if (allowedAction(target) == null) return
        runTask {
            refreshed = false
            loadingWeek = shown.start
            val result = withContext(Dispatchers.IO) { portal.change(shown, target) }
            if (result.status == ChangeStatus.VERIFIED) {
                if (result.priceChanged && showPrices) {
                    notice = "${result.status.message} Der Menüpreis hat sich geändert. Bitte im Portal prüfen."
                } else {
                    bookingConfirmation = BookingConfirmation(result.status.message)
                }
            } else {
                notice = result.status.message
            }
            save(result.week)
            refreshed = result.week.meals.isNotEmpty()
        }
    }
}
