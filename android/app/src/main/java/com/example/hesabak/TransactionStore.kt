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
    private val KEY = stringPreferencesKey("transactions")

    val transactions: Flow<List<Transaction>> = context.dataStore.data.map { prefs ->
        val json = prefs[KEY] ?: "[]"
        parseTransactions(json)
    }

    suspend fun save(list: List<Transaction>) {
        context.dataStore.edit { prefs ->
            prefs[KEY] = toJson(list)
        }
    }

    private fun toJson(list: List<Transaction>): String {
        val arr = JSONArray()
        list.forEach { tx ->
            val obj = JSONObject()
            obj.put("id", tx.id)
            obj.put("title", tx.title)
            obj.put("amount", tx.amount)
            obj.put("isIncome", tx.isIncome)
            obj.put("date", tx.date.toString())
            arr.put(obj)
        }
        return arr.toString()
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
                        date = LocalDate.parse(obj.getString("date"))
                    )
                )
            }
        } catch (e: Exception) { }
        return list
    }
}
