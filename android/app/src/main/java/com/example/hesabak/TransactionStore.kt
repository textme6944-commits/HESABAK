package com.example.hesabak

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

val Context.dataStore by preferencesDataStore(name = "hesabak_data")

class TransactionStore(private val context: Context) {
    private val TX_KEY = stringPreferencesKey("transactions")
    private val CAL_KEY = stringPreferencesKey("calendar_type")
    private val CUR_KEY = stringPreferencesKey("currency")

    val transactions: Flow<List<Transaction>> = context.dataStore.data.map { prefs ->
        parseTransactions(prefs[TX_KEY] ?: "[]")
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

    suspend fun saveCalendarType(type: CalendarType) {
        context.dataStore.edit { prefs -> prefs[CAL_KEY] = type.name }
    }

    suspend fun saveCurrency(c: Currency) {
        context.dataStore.edit { prefs -> prefs[CUR_KEY] = c.name }
    }

    private fun parseTransactions(json: String): List<Transaction> {
        val list = mutableListOf<Transaction>()
        try {
            val arr = JSONArray(json)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    Transaction(
                        id = obj.getLong("id"),
                        title = obj.getString("title"),
                        amount = obj.getLong("amount"),
                        isIncome = obj.getBoolean("isIncome"),
                        date = LocalDate.parse(obj.getString("date")),
                        category = obj.optString("category", ""),
                        reminderAt = if (obj.has("reminderAt")) obj.getLong("reminderAt") else null
                    )
                )
            }
        } catch (e: Exception) { }
        return list
    }
}
