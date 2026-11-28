package com.edpcmhash.warpcord.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FormatTest {

    @Test
    fun bytesUsesReadableUnits() {
        assertEquals("0 B", Format.bytes(0))
        assertEquals("512 B", Format.bytes(512))
        assertEquals("2.0 KB", Format.bytes(2048))
        assertEquals("1.5 MB", Format.bytes((1.5 * 1024 * 1024).toLong()))
        assertEquals("2.00 GB", Format.bytes(2L * 1024 * 1024 * 1024))
        assertEquals("—", Format.bytes(-1))
    }

    @Test
    fun durationFormatsMinutesAndHours() {
        assertEquals("—", Format.duration(0))
        assertEquals("0:05", Format.duration(5_000))
        assertEquals("1:05", Format.duration(65_000))
        assertEquals("2:00:00", Format.duration(7_200_000))
    }

    @Test
    fun hostPortBracketsIpv6() {
        assertEquals("162.159.192.1:2408", Format.hostPort("162.159.192.1", 2408))
        assertEquals("[2606:4700::1]:2408", Format.hostPort("2606:4700::1", 2408))
        assertEquals("—", Format.shortEndpoint("  ", 2408))
    }
}

class VersionsTest {

    @Test
    fun comparesNumericParts() {
        assertEquals(0, Versions.compare("6.0.0", "6.0.0"))
        assertEquals(1, Versions.compare("6.1.0", "6.0.9"))
        assertEquals(-1, Versions.compare("5.9.9", "6.0.0"))
        assertEquals(0, Versions.compare("v6.0", "6.0.0"))
        assertEquals(0, Versions.compare("6.0.0-beta", "6.0.0"))
    }

    @Test
    fun detectsNewerReleases() {
        assertTrue(Versions.isNewer("v6.1.0", "6.0.0"))
        assertFalse(Versions.isNewer("v6.0.0", "6.0.0"))
        assertFalse(Versions.isNewer(null, "6.0.0"))
        assertTrue(Versions.sameOrOlder("6.0.0", "6.0.0"))
    }
}
