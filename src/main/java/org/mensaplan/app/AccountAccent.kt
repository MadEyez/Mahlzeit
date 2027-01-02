package org.mensaplan.app

import android.content.Context
import androidx.core.content.edit

internal data class AccountBadge(val label: String, val accent: AccountAccent)

// The first upgrade may be a widget refresh. Assign the last account first, then
// the others in a repeatable order, regardless of which widget Android requests.
internal fun assignAccents(ids: Set<String>, saved: Map<String, *>): Map<String, AccountAccent> {
    val result = mutableMapOf<String, AccountAccent>()
    for (id in ids) {
        AccountAccent.entries.find { it.name == saved[id] }?.let { result[id] = it }
    }
    for (id in ids) {
        if (id !in result) {
            result[id] = AccountAccent.entries.minBy { accent -> result.values.count { it == accent } }
        }
    }
    return result
}

private val Context.accents get() = getSharedPreferences("account-accents", Context.MODE_PRIVATE)

@Synchronized
internal fun Context.accountAccent(id: String): AccountAccent {
    if (id == "demo") return AccountAccent.DENIM
    val saved = accents.all
    AccountAccent.entries.find { it.name == saved[id] }?.let { return it }
    val last = getSharedPreferences("settings", Context.MODE_PRIVATE).getString("last", null)
    val known = getSharedPreferences("widgets", Context.MODE_PRIVATE).getStringSet("accounts", null).orEmpty()
    val assigned = assignAccents(setOfNotNull(last) + known.sorted() + id, saved)
    accents.edit { assigned.forEach { (key, accent) -> putString(key, accent.name) } }
    return assigned.getValue(id)
}

@Synchronized
internal fun Context.saveAccent(id: String, accent: AccountAccent) {
    accents.edit { putString(id, accent.name) }
}

@Synchronized
internal fun Context.releaseAccent(id: String?, all: Boolean) {
    accents.edit { if (all) clear() else if (id != null) remove(id) }
}

internal fun accountInitial(name: String): String {
    val label = name.trim().ifEmpty { "?" }
    return String(Character.toChars(Character.toUpperCase(label.codePointAt(0))))
}
