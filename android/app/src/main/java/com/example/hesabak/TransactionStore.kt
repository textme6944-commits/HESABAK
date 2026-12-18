package com.example.hesabak

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

val Context.dataStore by preferencesDataStore(name = "hesabak_data")

// ── کلیدهای DataStore ──────────────────────────────
val PIN_KEY = stringPreferencesKey("pin_hash")
val USERNAME_KEY = stringPreferencesKey("username")
val PASSWORD_KEY = stringPreferencesKey("password_hash")
val LOGGED_IN_KEY = booleanPreferencesKey("logged_in")
val DARK_MODE_DEFAULT = booleanPreferencesKey("dark_mode_default")
val INSURANCE_KEY = stringPreferencesKey("insurances")
val NOTIF_ENABLED_KEY = booleanPreferencesKey("notif_enabled")
val NOTIF_INTERVAL_VALUE_KEY = intPreferencesKey("notif_interval_value")
val NOTIF_INTERVAL_UNIT_KEY = stringPreferencesKey("notif_interval_unit")
val NOTIF_TOTAL_SHOWS_KEY = intPreferencesKey("notif_total_shows")

// ── مدل‌ها ──────────────────────────────────────────
data class Insurance(
    val id: Long,
    val title: String,
    val type: String,
    val company: String,
    val amount: Long,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val reminderAt: Long? = null
)

data class UserSession(
    val username: String?,
    val loggedIn: Boolean
)

data class NotificationSettings(
    val enabled: Boolean = true,
    val intervalValue: Int = 1,
    val intervalUnit: String = "HOUR",
    val totalShows: Int = 1
)

// ── کلاس اصلی ذخیره‌سازی ────────────────────────────
class TransactionStore(private val context: Context) {
    private val TX_KEY = stringPreferencesKey("transactions")
    private val CHECK_KEY = stringPreferencesKey("checks")
    private val NOTE_KEY = stringPreferencesKey("notes")
    private val CAL_KEY = stringPreferencesKey("calendar_type")
    private val CUR_KEY = stringPreferencesKey("currency")

    val transactions: Flow<List<Transaction>> = context.dataStore.data.map {
        parseTransactions(it[TX_KEY] ?: "[]")
    }
    val checks: Flow<List<Check>> = context.dataStore.data.map {
        parseChecks(it[CHECK_KEY] ?: "[]")
    }
    val notes: Flow<List<Note>> = context.dataStore.data.map {
        parseNotes(it[NOTE_KEY] ?: "[]")
    }
    val insurances: Flow<List<Insurance>> = context.dataStore.data.map {
        parseInsurances(it[INSURANCE_KEY] ?: "[]")
    }
    val calendarType: Flow<CalendarType> = context.dataStore.data.map {
        when (it[CAL_KEY] ?: "GREGORIAN") {
            "JALALI" -> CalendarType.JALALI
            "HIJRI" -> CalendarType.HIJRI
            else -> CalendarType.GREGORIAN
        }
    }
    val currency: Flow<Currency> = context.dataStore.data.map {
        if (it[CUR_KEY] == "RIAL") Currency.RIAL else Currency.TOMAN
    }
    val notificationSettings: Flow<NotificationSettings> = context.dataStore.data.map {
        NotificationSettings(
            enabled = it[NOTIF_ENABLED_KEY] ?: true,
            intervalValue = it[NOTIF_INTERVAL_VALUE_KEY] ?: 1,
            intervalUnit = it[NOTIF_INTERVAL_UNIT_KEY] ?: "HOUR",
            totalShows = it[NOTIF_TOTAL_SHOWS_KEY] ?: 1
        )
    }
    val pinHash: Flow<String?> = context.dataStore.data.map { it[PIN_KEY] }
    val userSession: Flow<UserSession> = context.dataStore.data.map {
        UserSession(it[USERNAME_KEY], it[LOGGED_IN_KEY] ?: false)
    }
    val passwordHash: Flow<String?> = context.dataStore.data.map { it[PASSWORD_KEY] }
    val darkModeDefault: Flow<Boolean> = context.dataStore.data.map {
        it[DARK_MODE_DEFAULT] ?: true
    }

    suspend fun saveTransactions(list: List<Transaction>) {
        context.dataStore.edit { prefs ->
            val arr = JSONArray()
            list.forEach { tx ->
                val o = JSONObject()
                o.put("id", tx.id); o.put("title", tx.title); o.put("amount", tx.amount)
                o.put("isIncome", tx.isIncome); o.put("date", tx.date.toString())
                o.put("category", tx.category)
                tx.reminderAt?.let { o.put("reminderAt", it) }
                arr.put(o)
            }
            prefs[TX_KEY] = arr.toString()
        }
    }

    suspend fun saveChecks(list: List<Check>) {
        context.dataStore.edit { prefs ->
            val arr = JSONArray()
            list.forEach { c ->
                val o = JSONObject()
                o.put("id", c.id); o.put("title", c.title); o.put("amount", c.amount)
                o.put("date", c.date.toString()); o.put("isIssued", c.isIssued)
                c.reminderAt?.let { o.put("reminderAt", it) }
                arr.put(o)
            }
            prefs[CHECK_KEY] = arr.toString()
        }
    }

    suspend fun saveNotes(list: List<Note>) {
        context.dataStore.edit { prefs ->
            val arr = JSONArray()
            list.forEach { n ->
                val o = JSONObject()
                o.put("id", n.id); o.put("title", n.title); o.put("content", n.content)
                arr.put(o)
            }
            prefs[NOTE_KEY] = arr.toString()
        }
    }

    suspend fun saveInsurances(list: List<Insurance>) {
        context.dataStore.edit { prefs ->
            val arr = JSONArray()
            list.forEach { ins ->
                val o = JSONObject()
                o.put("id", ins.id); o.put("title", ins.title); o.put("type", ins.type)
                o.put("company", ins.company); o.put("amount", ins.amount)
                o.put("startDate", ins.startDate.toString())
                o.put("endDate", ins.endDate.toString())
                ins.reminderAt?.let { o.put("reminderAt", it) }
                arr.put(o)
            }
            prefs[INSURANCE_KEY] = arr.toString()
        }
    }

    suspend fun saveCalendarType(t: CalendarType) {
        context.dataStore.edit { it[CAL_KEY] = t.name }
    }

    suspend fun saveCurrency(c: Currency) {
        context.dataStore.edit { it[CUR_KEY] = c.name }
    }

    suspend fun saveNotificationSettings(s: NotificationSettings) {
        context.dataStore.edit { prefs ->
            prefs[NOTIF_ENABLED_KEY] = s.enabled
            prefs[NOTIF_INTERVAL_VALUE_KEY] = s.intervalValue
            prefs[NOTIF_INTERVAL_UNIT_KEY] = s.intervalUnit
            prefs[NOTIF_TOTAL_SHOWS_KEY] = s.totalShows
        }
    }

    suspend fun savePin(hash: String) {
        context.dataStore.edit { it[PIN_KEY] = hash }
    }

    suspend fun clearPin() {
        context.dataStore.edit { it.remove(PIN_KEY) }
    }

    suspend fun saveUser(username: String, passwordHash: String) {
        context.dataStore.edit { prefs ->
            prefs[USERNAME_KEY] = username
            prefs[PASSWORD_KEY] = passwordHash
            prefs[LOGGED_IN_KEY] = true
        }
    }

    suspend fun login() {
        context.dataStore.edit { it[LOGGED_IN_KEY] = true }
    }

    suspend fun logout() {
        context.dataStore.edit { it[LOGGED_IN_KEY] = false }
    }

    suspend fun saveDarkModeDefault(dark: Boolean) {
        context.dataStore.edit { it[DARK_MODE_DEFAULT] = dark }
    }

    private fun parseTransactions(json: String): List<Transaction> {
        val list = mutableListOf<Transaction>()
        try {
            val arr = JSONArray(json)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(Transaction(
                    id = o.getLong("id"), title = o.getString("title"),
                    amount = o.getLong("amount"), isIncome = o.getBoolean("isIncome"),
                    date = LocalDate.parse(o.getString("date")),
                    category = o.optString("category", ""),
                    reminderAt = if (o.has("reminderAt")) o.getLong("reminderAt") else null
                ))
            }
        } catch (e: Exception) { }
        return list
    }

    private fun parseChecks(json: String): List<Check> {
        val list = mutableListOf<Check>()
        try {
            val arr = JSONArray(json)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(Check(
                    id = o.getLong("id"), title = o.getString("title"),
                    amount = o.getLong("amount"),
                    date = LocalDate.parse(o.getString("date")),
                    isIssued = o.getBoolean("isIssued"),
                    reminderAt = if (o.has("reminderAt")) o.getLong("reminderAt") else null
                ))
            }
        } catch (e: Exception) { }
        return list
    }

    private fun parseNotes(json: String): List<Note> {
        val list = mutableListOf<Note>()
        try {
            val arr = JSONArray(json)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(Note(
                    id = o.getLong("id"), title = o.getString("title"),
                    content = o.getString("content")
                ))
            }
        } catch (e: Exception) { }
        return list
    }

    private fun parseInsurances(json: String): List<Insurance> {
        val list = mutableListOf<Insurance>()
        try {
            val arr = JSONArray(json)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(Insurance(
                    id = o.getLong("id"), title = o.getString("title"),
                    type = o.getString("type"), company = o.getString("company"),
                    amount = o.getLong("amount"),
                    startDate = LocalDate.parse(o.getString("startDate")),
                    endDate = LocalDate.parse(o.getString("endDate")),
                    reminderAt = if (o.has("reminderAt")) o.getLong("reminderAt") else null
                ))
            }
        } catch (e: Exception) { }
        return list
    }
}
