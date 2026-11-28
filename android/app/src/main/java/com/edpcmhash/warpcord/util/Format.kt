package com.edpcmhash.warpcord.util

import java.util.Locale
import kotlin.math.abs

/** Small pure helpers shared by the UI and the tests. */
object Format {

    fun bytes(value: Long): String {
        if (value < 0) return "—"
        if (value < 1024) return "$value B"
        val kb = value / 1024.0
        if (kb < 1024) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024) return String.format(Locale.US, "%.1f MB", mb)
        return String.format(Locale.US, "%.2f GB", mb / 1024.0)
    }

    fun duration(millis: Long): String {
        if (millis <= 0) return "—"
        val totalSeconds = millis / 1000
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    }

    fun hostPort(host: String, port: Int): String =
        if (host.contains(':')) "[$host]:$port" else "$host:$port"

    fun shortEndpoint(host: String, port: Int): String {
        val trimmed = host.trim()
        return if (trimmed.isEmpty()) "—" else hostPort(trimmed, port)
    }
}

/**
 * "6.0.0" style comparison, tolerant of a leading v and trailing suffixes
 * (mirrors the desktop VersionUtil so both clients order releases the same way).
 */
object Versions {

    fun compare(left: String?, right: String?): Int {
        val a = parts(left)
        val b = parts(right)
        val size = maxOf(a.size, b.size)
        for (index in 0 until size) {
            val x = a.getOrElse(index) { 0 }
            val y = b.getOrElse(index) { 0 }
            if (x != y) return if (x < y) -1 else 1
        }
        return 0
    }

    fun isNewer(candidate: String?, current: String?): Boolean = compare(candidate, current) > 0

    private fun parts(value: String?): List<Int> {
        val cleaned = (value ?: "").trim().trimStart('v', 'V')
        if (cleaned.isEmpty()) return emptyList()
        return cleaned.split('.', '-', '+').mapNotNull { chunk ->
            val digits = chunk.takeWhile { it.isDigit() }
            if (digits.isEmpty()) null else digits.toIntOrNull()
        }
    }

    fun sameOrOlder(candidate: String?, current: String?): Boolean = compare(candidate, current) <= 0

    fun describe(candidate: String?, current: String?): String {
        val diff = abs(compare(candidate, current))
        return if (diff == 0) "same" else if (isNewer(candidate, current)) "newer" else "older"
    }
}
