package com.edpcmhash.warpcord.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StringsTest {

    @Test
    fun bothLanguagesHaveTheSameKeys() {
        val trKeys = Strings.values(Strings.TR).keys
        val enKeys = Strings.values(Strings.EN).keys
        assertEquals(trKeys, enKeys)
    }

    @Test
    fun translationsAreNotIdenticalForTextualKeys() {
        val tr = Strings.values(Strings.TR)
        val en = Strings.values(Strings.EN)
        // "repair" is the same word in both? No: Onar/Repair. Guard a few known ones.
        listOf("tagline", "connect", "disconnect", "logs", "about").forEach { key ->
            assertFalse("$key should differ", tr[key] == en[key])
        }
    }

    @Test
    fun unknownKeyFallsBackToItself() {
        assertEquals("nope", Strings.get(Strings.TR, "nope"))
        assertEquals("nope", Strings.get(Strings.EN, "nope"))
    }

    @Test
    fun keysAreNotEmpty() {
        assertTrue(Strings.keys().isNotEmpty())
        Strings.keys().forEach { key ->
            assertTrue(Strings.get(Strings.TR, key).isNotEmpty())
            assertTrue(Strings.get(Strings.EN, key).isNotEmpty())
        }
    }
}
