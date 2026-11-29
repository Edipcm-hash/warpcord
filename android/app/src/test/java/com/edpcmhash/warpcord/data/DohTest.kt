package com.edpcmhash.warpcord.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DohTest {

    @Test
    fun parsesCloudflareJson() {
        val json = """{"Status":0,"Answer":[{"name":"discord.com","type":1,"TTL":230,"data":"162.159.138.232"},{"name":"discord.com","type":1,"TTL":230,"data":"162.159.128.233"}]}"""
        val addresses = Doh.parseAnswers(json)
        assertEquals(2, addresses.size)
        assertEquals("162.159.138.232", addresses[0].hostAddress)
    }

    @Test
    fun ignoresNonAddressRecords() {
        val json = """{"Status":0,"Answer":[{"type":5,"data":"alias.discord.com"},{"type":1,"data":"162.159.138.232"}]}"""
        val addresses = Doh.parseAnswers(json)
        assertEquals(1, addresses.size)
    }

    @Test
    fun emptyOnGarbage() {
        assertTrue(Doh.parseAnswers("nope").isEmpty())
        assertTrue(Doh.parseAnswers("{}").isEmpty())
        assertTrue(Doh.parseAnswers("""{"Answer":[]}""").isEmpty())
    }
}
