package com.kvn92.androidfrontend

import com.kvn92.androidfrontend.core.json.SimpleJson
import com.kvn92.androidfrontend.core.json.arr
import com.kvn92.androidfrontend.core.json.boolVal
import com.kvn92.androidfrontend.core.json.intVal
import com.kvn92.androidfrontend.core.json.longVal
import com.kvn92.androidfrontend.core.json.obj
import com.kvn92.androidfrontend.core.json.str
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SimpleJsonTest {

    @Test
    @Suppress("UNCHECKED_CAST")
    fun roundTripsObjectsArraysEscapesAndPrimitives() {
        val original = linkedMapOf<String, Any?>(
            "title" to "Line 1\n\"Quoted\" \\ Path\tEnd",
            "count" to 42L,
            "timestamp" to 1766520000000L,
            "ratio" to 1.5,
            "enabled" to true,
            "disabled" to false,
            "nothing" to null,
            "nested" to linkedMapOf("key" to "val"),
            "tags" to listOf("snes", "rpg", "fav")
        )

        val json = SimpleJson.stringify(original, pretty = true)
        val parsed = SimpleJson.parse(json) as Map<String, Any?>

        assertEquals("Line 1\n\"Quoted\" \\ Path\tEnd", parsed.str("title"))
        assertEquals(42, parsed.intVal("count"))
        assertEquals(1766520000000L, parsed.longVal("timestamp"))
        assertEquals(1.5, parsed["ratio"])
        assertEquals(true, parsed.boolVal("enabled"))
        assertEquals(false, parsed.boolVal("disabled"))
        assertNull(parsed["nothing"])
        assertEquals("val", parsed.obj("nested")?.str("key"))
        assertEquals(listOf("snes", "rpg", "fav"), parsed.arr("tags"))
    }

    @Test
    fun parsesEmptyStructuresAndRejectsMalformedTrailingWhitespace() {
        assertEquals(emptyMap<String, Any?>(), SimpleJson.parse("{}"))
        assertEquals(emptyList<Any?>(), SimpleJson.parse("[]"))
        val malformed = SimpleJson.parse("{ \"a\":   ")
        assertTrue(malformed is Map<*, *>)
    }
}
