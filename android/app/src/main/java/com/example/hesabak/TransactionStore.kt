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

val NOTIF_ENABLED_KEY = booleanPreferencesKey("notif_enabled")
val NOTIF_INTERVAL_VALUE_KEY = intPreferencesKey("notif_interval_value")
val NOTIF_INTERVAL_UNIT_KEY = stringPreferencesKey("notif_interval_unit")
val NOTIF_TOTAL_SHOWS_KEY = intPreferencesKey("notif_total_shows")

data class NotificationSettings(
    val enabled: Boolean = true,
    val intervalValue: Int = 1,
    val intervalUnit: String = "HOUR",
    val totalShows: Int = 1
)

class TransactionStore(private val context: Context) {
    private val TX_KEY = stringPreferencesKey("transactions")
    private val CHECK_KEY = stringPreferencesKey("checks")
    private val NOTE_KEY = stringPreferencesKey("notes")
    private val CAL_KEY = stringPreferencesKey("calendar_type")
    private val CUR_KEY = stringPreferencesKey("currency")

    val transactions: Flow<List<Transaction>> = context.dataStore.data.map { prefs ->
        parseTransactions(prefs[TX_KEY] ?: "[]")
    }

    val checks: Flow<List<Check>> = context.dataStore.data.map { prefs ->
        parseChecks(prefs[CHECK_KEY] ?: "[]")
    }

    val notes: Flow<List<Note>> = context.dataStore.data.map { prefs ->
        parseNotes(prefs[NOTE_KEY] ?: "[]")
    }

    val calendarType: Flow<CalendarType> = context.dataStore.data.map { prefs ->
        when (prefs[CAL_KEY] ?: "GREGORIAN") {
            "JALALI" -> CalendarType.JALALI
            "HIJRI" -> CalendarType.HIJRI
            else -> CalendarType.GREGORIAN
        }
    }

    val currency: Flow<Currency> = context.dataStore.data.map { prefs ->
        when (prefs[CUR_KEY] ?: "TOMAN") {
            "RIAL" -> Currency.RIAL
            else -> Currency.TOMAN
        }
    }

    val notificationSettings: Flow<NotificationSettings> = context.dataStore.data.map { prefs ->
        NotificationSettings(
            enabled = prefs[NOTIF_ENABLED_KEY] ?: true,
            intervalValue = prefs[NOTIF_INTERVAL_VALUE_KEY] ?: 1,
            intervalUnit = prefs[NOTIF_INTERVAL_UNIT_KEY] ?: "HOUR",
            totalShows = prefs[NOTIF_TOTAL_SHOWS_KEY] ?: 1
        )
    }

    suspend fun saveTransactions(list: List<Transaction>) {
        context.dataStore.edit { prefs ->
            val arr = JSONArray()
            list.forEach { tx ->
                val obj = JSONObject()
                obj.put("id", tx.id)
                obj.put("title", tx.title)
                obj.put("amount", tx.amount)
                obj.put("isIncome", tx.isIncome)
                obj.put("date", tx.date.toString())
                obj.put("category", tx.category)
                tx.reminderAt?.let { obj.put("reminderAt", it) }
                arr.put(obj)
            }
            prefs[TX_KEY] = arr.toString()
        }
    }

    suspend fun saveChecks(list: List<Check>) {
        context.dataStore.edit { prefs ->
            val arr = JSONArray()
            list.forEach { c ->
                val obj = JSONObject()
                obj.put("id", c.id)
                obj.put("title", c.title)
                obj.put("amount", c.amount)
                obj.put("date", c.date.toString())
                obj.put("isIssued", c.isIssued)
                c.reminderAt?.let { obj.put("reminderAt", it) }
                arr.put(obj)
            }
            prefs[CHECK_KEY] = arr.toString()
        }
    }

    suspend fun saveNotes(list: List<Note>) {
        context.dataStore.edit { prefs ->
            val arr = JSONArray()
            list.forEach { n ->
                val obj = JSONObject()
                obj.put("id", n.id)
                obj.put("title", n.title)
                obj.put("content", n.content)
                arr.put(obj)
            }
            prefs[NOTE_KEY] = arr.toString()
        }
    }

    suspend fun saveCalendarType(type: CalendarType) {
        context.dataStore.edit { prefs -> prefs[CAL_KEY] = type.name }
    }

    suspend fun saveCurrency(c: Currency) {
        context.dataStore.edit { prefs -> prefs[CUR_KEY] = c.name }
    }

    suspend fun saveNotificationSettings(s: NotificationSettings) {
        context.dataStore.edit { prefs ->
            prefs[NOTIF_ENABLED_KEY] = s.enabled
            prefs[NOTIF_INTERVAL_VALUE_KEY] = s.intervalValue
            prefs[NOTIF_INTERVAL_UNIT_KEY] = s.intervalUnit
            prefs[NOTIF_TOTAL_SHOWS_KEY] = s.totalShows
        }
    }

    private fun parseTransactions(json: String): List<Transaction> {
        val list = mutableListOf<Transaction>()
        try {
            val arr = JSONArray(json)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(Transaction(
                    id = obj.getLong("id"),
                    title = obj.getString("title"),
                    amount = obj.getLong("amount"),
                    isIncome = obj.getBoolean("isIncome"),
                    date = LocalDate.parse(obj.getString("date")),
                    category = obj.optString("category", ""),
                    reminderAt = if (obj.has("reminderAt")) obj.getLong("reminderAt") else null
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
                val obj = arr.getJSONObject(i)
                list.add(Check(
                    id = obj.getLong("id"),
                    title = obj.getString("title"),
                    amount = obj.getLong("amount"),
                    date = LocalDate.parse(obj.getString("date")),
                    isIssued = obj.getBoolean("isIssued"),
                    reminderAt = if (obj.has("reminderAt")) obj.getLong("reminderAt") else null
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
                val obj = arr.getJSONObject(i)
                list.add(Note(
                    id = obj.getLong("id"),
                    title = obj.getString("title"),
                    content = obj.getString("content")
                ))
            }
        } catch (e: Exception) { }
        return list
    }
}
