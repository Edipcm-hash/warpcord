package com.edpcmhash.warpcord.log

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class LogKind { INFO, OK, WARN, ERROR, STEP, HEADER }

data class LogLine(
    val time: String,
    val kind: LogKind,
    val message: String
)

/**
 * Bounded, thread-safe log used by the tunnel, the registration and the UI.
 * Classification mirrors the desktop LogPane so colours stay consistent.
 */
object AppLog {

    private const val LIMIT = 400
    private val lock = Any()
    private val lines = ArrayDeque<LogLine>()
    private val stamp = SimpleDateFormat("HH:mm:ss", Locale.US)

    private val _state = MutableStateFlow<List<LogLine>>(emptyList())
    val state: StateFlow<List<LogLine>> = _state.asStateFlow()

    fun add(message: String, kind: LogKind = LogKind.INFO) {
        val line = LogLine(stamp.format(Date()), kind, message)
        synchronized(lock) {
            lines.addLast(line)
            while (lines.size > LIMIT) lines.removeFirst()
            _state.value = lines.toList()
        }
    }

    fun info(message: String) = add(message, LogKind.INFO)
    fun ok(message: String) = add(message, LogKind.OK)
    fun warn(message: String) = add(message, LogKind.WARN)
    fun error(message: String) = add(message, LogKind.ERROR)
    fun step(message: String) = add(message, LogKind.STEP)
    fun header(message: String) = add(message, LogKind.HEADER)

    fun snapshot(): List<LogLine> = synchronized(lock) { lines.toList() }

    fun clear() {
        synchronized(lock) {
            lines.clear()
            _state.value = emptyList()
        }
    }

    /** Pure classifier kept for tests and for parsing engine-style text. */
    fun classify(text: String): LogKind {
        val trimmed = text.trim()
        return when {
            trimmed.startsWith("---") -> LogKind.HEADER
            trimmed.startsWith("==>") || trimmed.startsWith("===>") -> LogKind.STEP
            trimmed.contains("[ OK ]") || trimmed.contains("[ok]") -> LogKind.OK
            trimmed.contains("[!]") || trimmed.contains("HATA", ignoreCase = true) ||
                trimmed.contains("ERROR", ignoreCase = true) -> LogKind.ERROR
            trimmed.contains("UYARI", ignoreCase = true) ||
                trimmed.contains("WARN", ignoreCase = true) -> LogKind.WARN
            else -> LogKind.INFO
        }
    }

    fun text(): String = snapshot().joinToString("\n") { "${it.time}  ${it.message}" }
}
