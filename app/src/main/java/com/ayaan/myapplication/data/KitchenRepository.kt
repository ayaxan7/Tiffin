package com.ayaan.myapplication.data

import android.content.res.AssetManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray

class KitchenRepository(private val assets: AssetManager) {
    suspend fun load(): List<Kitchen> = withContext(Dispatchers.IO) {
        assets.open("kitchens.json").bufferedReader().use { parseKitchens(it.readText()) }
    }
}

fun parseKitchens(json: String): List<Kitchen> {
    val array = JSONArray(json)
    val ids = mutableSetOf<String>()
    return List(array.length()) { index ->
        val item = array.getJSONObject(index)
        fun text(key: String) = item.getString(key).also { require(it.isNotBlank()) { "Empty $key" } }
        val id = text("id")
        require(id.matches(Regex("[a-z0-9-]+")) && ids.add(id)) { "Invalid or duplicate kitchen ID" }
        val category = text("category")
        require(category in listOf("veg", "non-veg"))
        val menu = item.getJSONArray("menu")
        require(menu.length() == 7) { "A full weekly menu is required" }
        val days = List(menu.length()) { day ->
            val entry = menu.getJSONObject(day)
            MenuDay(entry.getString("day"), entry.getString("meal")).also {
                require(it.day.isNotBlank() && it.meal.isNotBlank())
            }
        }
        require(days.map { it.day }.toSet() == setOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"))
        Kitchen(id, text("name"), text("cuisine"), item.getInt("price").also { require(it > 0) },
            category == "veg", item.getDouble("rating").also { require(it in 0.0..5.0) },
            text("neighbourhood"), text("description"), days)
    }
}
