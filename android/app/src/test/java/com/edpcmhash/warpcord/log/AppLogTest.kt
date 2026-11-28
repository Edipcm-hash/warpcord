package com.edpcmhash.warpcord.log

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLogTest {

    @Test
    fun classifiesEngineStyleLines() {
        assertEquals(LogKind.OK, AppLog.classify("03:00 [ OK ] bir şey"))
        assertEquals(LogKind.ERROR, AppLog.classify("[!] HATA oldu"))
        assertEquals(LogKind.WARN, AppLog.classify("UYARI: dikkat"))
        assertEquals(LogKind.HEADER, AppLog.classify("--- Doğrulama ---"))
        assertEquals(LogKind.STEP, AppLog.classify("===> uçlar deneniyor"))
        assertEquals(LogKind.INFO, AppLog.classify("outbound/direct connection"))
    }

    @Test
    fun keepsBoundedHistory() {
        AppLog.clear()
        repeat(450) { AppLog.info("satır $it") }
        assertEquals(400, AppLog.snapshot().size)
        assertTrue(AppLog.text().contains("satır 449"))
        AppLog.clear()
    }
}
