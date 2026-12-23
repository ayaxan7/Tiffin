package com.ayaan.myapplication

import com.ayaan.myapplication.data.parseKitchens
import java.io.File
import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Test

class KitchenRepositoryTest {
    private fun asset() = File("src/main/assets/kitchens.json").readText()
    @Test fun bundledDataHasTwelveUniqueCompleteKitchens() {
        val kitchens = parseKitchens(asset())
        assertEquals(12, kitchens.size)
        assertEquals(12, kitchens.map { it.id }.toSet().size)
        assertTrue(kitchens.all { it.menu.size == 7 })
        assertTrue(kitchens.any { it.vegetarian } && kitchens.any { !it.vegetarian })
    }
    @Test fun emptyArrayIsValidEmptyState() { assertTrue(parseKitchens("[]").isEmpty()) }
    @Test fun malformedDataFails() { assertThrows(Exception::class.java) { parseKitchens("{broken") } }
    @Test fun missingRequiredFieldFails() { assertThrows(Exception::class.java) { parseKitchens("[{}]") } }
    @Test fun duplicateIdsFail() {
        val json = JSONArray(asset()); json.put(json.getJSONObject(0))
        assertThrows(IllegalArgumentException::class.java) { parseKitchens(json.toString()) }
    }
    @Test fun incompleteWeekFails() {
        val json = JSONArray(asset()); json.getJSONObject(0).put("menu", JSONArray())
        assertThrows(IllegalArgumentException::class.java) { parseKitchens(json.toString()) }
    }
    @Test fun invalidPriceFails() {
        val json = JSONArray(asset()); json.getJSONObject(0).put("price", -1)
        assertThrows(IllegalArgumentException::class.java) { parseKitchens(json.toString()) }
    }
}
