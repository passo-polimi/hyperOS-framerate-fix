package com.hyperos.clash120hz.core

import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.hyperos.clash120hz.shizuku.ShizukuHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class FixStatus {
    RUNNING,
    SUCCESS,
    FAILURE,
    SKIPPED
}

data class CommandResult(
    val command: String,
    val isSuccess: Boolean,
    val output: String
)

data class LogEntry(
    val id: Long = System.currentTimeMillis(),
    val timestamp: Long = System.currentTimeMillis(),
    val formattedTime: String,
    val source: String,
    val status: FixStatus,
    val summary: String,
    val details: List<CommandResult> = emptyList()
)

object FixManager {

    private const val PREFS_NAME = "hyperos_fixer_prefs"
    private const val KEY_AUTO_FIX_ENABLED = "auto_fix_enabled"
    private const val KEY_LAST_FIX_TIME = "last_fix_time"
    private const val COOLDOWN_MS = 10 * 60 * 1000L // 10 minutes debounce

    private val COMMANDS = listOf(
        "pm clear com.miui.powerkeeper",
        "settings put system min_refresh_rate 120.0",
        "settings put system peak_refresh_rate 120.0"
    )

    private val mutex = Mutex()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val timeFormatter = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    private var appContext: Context? = null
    private var prefs: SharedPreferences? = null

    private val _isAutoFixEnabled = MutableStateFlow(true)
    val isAutoFixEnabled: StateFlow<Boolean> = _isAutoFixEnabled.asStateFlow()

    private val _isFixing = MutableStateFlow(false)
    val isFixing: StateFlow<Boolean> = _isFixing.asStateFlow()

    private val _lastFixTime = MutableStateFlow(0L)
    val lastFixTime: StateFlow<Long> = _lastFixTime.asStateFlow()

    private val _logEntries = MutableStateFlow<List<LogEntry>>(emptyList())
    val logEntries: StateFlow<List<LogEntry>> = _logEntries.asStateFlow()

    fun init(context: Context) {
        val app = context.applicationContext
        appContext = app
        prefs = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        val savedAutoFix = prefs?.getBoolean(KEY_AUTO_FIX_ENABLED, true) ?: true
        val savedLastFix = prefs?.getLong(KEY_LAST_FIX_TIME, 0L) ?: 0L

        _isAutoFixEnabled.value = savedAutoFix
        _lastFixTime.value = savedLastFix
    }

    fun setAutoFixEnabled(enabled: Boolean) {
        _isAutoFixEnabled.value = enabled
        prefs?.edit()?.putBoolean(KEY_AUTO_FIX_ENABLED, enabled)?.apply()
    }

    fun clearLogs() {
        _logEntries.value = emptyList()
    }

    suspend fun triggerFix(force: Boolean = false, source: String = "Manuale"): Boolean = mutex.withLock {
        val now = System.currentTimeMillis()
        val elapsed = now - _lastFixTime.value

        // Check debounce cooldown if not forced
        if (!force && elapsed < COOLDOWN_MS) {
            val minutesAgo = (elapsed / 60000).toInt()
            val remainingMin = ((COOLDOWN_MS - elapsed) / 60000) + 1
            val entry = LogEntry(
                formattedTime = timeFormatter.format(Date(now)),
                source = source,
                status = FixStatus.SKIPPED,
                summary = "Debounce attivo: ultimo fix $minutesAgo min fa. Prossimo consentito tra ~$remainingMin min.",
                details = emptyList()
            )
            appendLog(entry)
            return false
        }

        _isFixing.value = true
        val executionDetails = mutableListOf<CommandResult>()
        var allSucceeded = true

        try {
            for (cmd in COMMANDS) {
                val result = ShizukuHelper.executeCommand(cmd)
                if (result.isSuccess) {
                    executionDetails.add(
                        CommandResult(command = cmd, isSuccess = true, output = result.getOrNull() ?: "OK")
                    )
                } else {
                    allSucceeded = false
                    val errorMsg = result.exceptionOrNull()?.message ?: "Errore sconosciuto"
                    executionDetails.add(
                        CommandResult(command = cmd, isSuccess = false, output = errorMsg)
                    )
                }
            }

            val finishTime = System.currentTimeMillis()
            val status = if (allSucceeded) FixStatus.SUCCESS else FixStatus.FAILURE
            val summary = if (allSucceeded) {
                "Tutti i 3 comandi eseguiti con successo. 120Hz applicato!"
            } else {
                "Fix fallito su uno o più comandi. Verifica permessi Shizuku."
            }

            val entry = LogEntry(
                formattedTime = timeFormatter.format(Date(finishTime)),
                source = source,
                status = status,
                summary = summary,
                details = executionDetails
            )
            appendLog(entry)

            if (allSucceeded) {
                _lastFixTime.value = finishTime
                prefs?.edit()?.putLong(KEY_LAST_FIX_TIME, finishTime)?.apply()
                showToast("⚡ HyperOS 120Hz sbloccato!")
            } else {
                showToast("❌ Fix 120Hz fallito (controlla i log)")
            }

            return allSucceeded
        } finally {
            _isFixing.value = false
        }
    }

    private fun appendLog(entry: LogEntry) {
        val updated = ArrayList<LogEntry>(_logEntries.value.size + 1)
        updated.add(0, entry) // prepend newest first
        if (updated.size > 50) {
            _logEntries.value = updated.subList(0, 50)
        } else {
            _logEntries.value = updated
        }
    }

    private fun showToast(message: String) {
        appContext?.let { ctx ->
            mainHandler.post {
                Toast.makeText(ctx, message, Toast.LENGTH_SHORT).show()
            }
        }
    }
}
