package com.hyperos.clash120hz.shizuku

import android.content.pm.PackageManager
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

enum class ShizukuStatus {
    UNAVAILABLE,
    PERMISSION_REQUIRED,
    AUTHORIZED
}

object ShizukuHelper {

    private const val TAG = "ShizukuHelper"
    const val SHIZUKU_REQUEST_CODE = 2001

    private val _status = MutableStateFlow(ShizukuStatus.UNAVAILABLE)
    val status: StateFlow<ShizukuStatus> = _status.asStateFlow()

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        Log.d(TAG, "Shizuku Binder received")
        refreshStatus()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        Log.w(TAG, "Shizuku Binder dead")
        refreshStatus()
    }

    private val permissionResultListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == SHIZUKU_REQUEST_CODE) {
            Log.d(TAG, "Shizuku permission result: $grantResult")
            refreshStatus()
        }
    }

    fun init() {
        try {
            Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
            Shizuku.addBinderDeadListener(binderDeadListener)
            Shizuku.addRequestPermissionResultListener(permissionResultListener)
            refreshStatus()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize Shizuku listeners", e)
        }
    }

    fun cleanup() {
        try {
            Shizuku.removeBinderReceivedListener(binderReceivedListener)
            Shizuku.removeBinderDeadListener(binderDeadListener)
            Shizuku.removeRequestPermissionResultListener(permissionResultListener)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to cleanup Shizuku listeners", e)
        }
    }

    fun refreshStatus() {
        _status.value = checkCurrentStatus()
    }

    private fun checkCurrentStatus(): ShizukuStatus {
        return try {
            if (!Shizuku.pingBinder()) {
                ShizukuStatus.UNAVAILABLE
            } else if (Shizuku.isPreV11()) {
                // Pre-v11 legacy check
                ShizukuStatus.UNAVAILABLE
            } else {
                val permission = Shizuku.checkSelfPermission()
                if (permission == PackageManager.PERMISSION_GRANTED) {
                    ShizukuStatus.AUTHORIZED
                } else {
                    ShizukuStatus.PERMISSION_REQUIRED
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error checking Shizuku status: ${e.message}")
            ShizukuStatus.UNAVAILABLE
        }
    }

    fun isAuthorized(): Boolean {
        refreshStatus()
        return _status.value == ShizukuStatus.AUTHORIZED
    }

    fun requestPermission() {
        try {
            if (Shizuku.pingBinder() && !Shizuku.isPreV11()) {
                Shizuku.requestPermission(SHIZUKU_REQUEST_CODE)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error requesting Shizuku permission", e)
        }
    }

    private val newProcessMethod by lazy {
        try {
            Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            ).apply { isAccessible = true }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to resolve Shizuku.newProcess method via reflection", e)
            null
        }
    }

    /**
     * Executes a shell command with UID 2000 (shell) via Shizuku.
     * Uses Shizuku.newProcess on Dispatchers.IO via reflection.
     */
    suspend fun executeCommand(command: String): Result<String> = withContext(Dispatchers.IO) {
        if (!Shizuku.pingBinder()) {
            return@withContext Result.failure(
                IllegalStateException("Servizio Shizuku non avviato o non raggiungibile.")
            )
        }

        if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            return@withContext Result.failure(
                SecurityException("Autorizzazione Shizuku non concessa all'app.")
            )
        }

        var process: Process? = null
        try {
            val method = newProcessMethod ?: return@withContext Result.failure(
                IllegalStateException("Impossibile accedere alle API di esecuzione Shizuku (newProcess).")
            )

            Log.d(TAG, "Executing command: $command")
            val cmdArray = arrayOf("sh", "-c", command)
            process = method.invoke(null, cmdArray, null, null) as Process

            val stdout = process.inputStream.bufferedReader().use { it.readText() }.trim()
            val stderr = process.errorStream.bufferedReader().use { it.readText() }.trim()

            val exitCode = process.waitFor()
            Log.d(TAG, "Command finished. Exit code: $exitCode, stdout: '$stdout', stderr: '$stderr'")

            if (exitCode == 0) {
                val output = stdout.ifEmpty {
                    if (stderr.isNotEmpty()) "Completed with notice: $stderr" else "Success"
                }
                Result.success(output)
            } else {
                val errorDetails = when {
                    stderr.isNotEmpty() -> stderr
                    stdout.isNotEmpty() -> stdout
                    else -> "Exit code: $exitCode"
                }
                Result.failure(RuntimeException("Command failed (exit $exitCode): $errorDetails"))
            }
        } catch (e: Exception) {
            Log.e(TAG, "Execution exception for '$command': ${e.message}", e)
            Result.failure(e)
        } finally {
            process?.destroy()
        }
    }
}
