package com.sukisu.ultra.ui.util

import com.sukisu.ultra.R
import com.sukisu.ultra.ksuApp
import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

// KSU Toolkit helpers. Talks to `ksud toolkit` (benchmark, flag overrides,
// Zygisk umount-provider hint); everything else on the page opens the
// existing ZephyrSU screens.

internal data class ToolkitStatus(
    val version: Int,
    val realFlags: Int,
    val flagsSupported: Boolean,
    val flagsMask: Int,
    val flagsValue: Int,
    val flagsEditable: Int,
    val kernelUmount: Boolean,
    val kernelUmountSupported: Boolean,
    val provider: String,
    val benchRecovered: Boolean,
    /** A benchmark is holding sulog, adb root and su_compat at temporary values. */
    val benchRunning: Boolean,
) {
    /** Flags as this app sees them. */
    val flags get() = (realFlags and flagsMask.inv()) or (flagsValue and flagsMask)
}

internal data class ToolkitBenchSample(val test: Int, val syscall: String, val ns: Long, val tracked: Boolean)

internal data class ToolkitBenchRound(val sucompat: Boolean, val totalNs: Long, val results: List<ToolkitBenchSample>)

internal data class ToolkitBenchResult(
    val kernel: String,
    val cpu: Int,
    val mode: String,
    val freqMhz: Int?,
    val iterations: Int,
    val seccomp: Int,
    val rounds: List<ToolkitBenchRound>,
)

internal class ToolkitRootUnavailable : Exception()

internal object ToolkitHelper {
    private fun shellQuote(arg: String) = "'" + arg.replace("'", "'\\''") + "'"

    private suspend fun exec(newShell: Boolean, vararg args: String): List<String> = withContext(Dispatchers.IO) {
        val command = (listOf(getKsuDaemonPath(), "toolkit") + args).joinToString(" ", transform = ::shellQuote)
        if (!newShell) {
            val shell = getRootShell(globalMnt = true)
            if (shell.isRoot && shell.isAlive) return@withContext runCommand(shell, command)
        }
        withNewRootShell(globalMnt = true) { runCommand(this, command) }
    }

    private fun runCommand(shell: Shell, command: String): List<String> {
        if (!shell.isRoot || !shell.isAlive) throw ToolkitRootUnavailable()
        val output = ArrayList<String>()
        val errors = ArrayList<String>()
        val result = shell.newJob().add(command).to(output, errors).exec()
        check(result.code == 0) {
            errors.joinToString("\n").ifBlank { ksuApp.getString(R.string.toolkit_command_failed, result.code) }
        }
        return output
    }

    private fun jsonLine(output: List<String>): JSONObject {
        val line = output.findLast { it.trim().startsWith("{") }
        return JSONObject(line.orEmpty().trim())
    }

    suspend fun status(): ToolkitStatus {
        val json = jsonLine(exec(false, "status"))
        val kernel = json.getJSONObject("kernel")
        val flags = json.getJSONObject("flags")
        val umount = json.getJSONObject("umount")
        return ToolkitStatus(
            version = kernel.getLong("version").toInt(),
            realFlags = kernel.getLong("flags").toInt(),
            flagsSupported = flags.getBoolean("supported"),
            flagsMask = flags.getLong("mask").toInt(),
            flagsValue = flags.getLong("value").toInt(),
            flagsEditable = flags.getLong("editable").toInt(),
            kernelUmount = umount.getBoolean("kernel_umount"),
            kernelUmountSupported = umount.getBoolean("kernel_umount_supported"),
            provider = umount.getString("provider"),
            benchRecovered = json.optBoolean("bench_recovered"),
            benchRunning = json.optBoolean("bench_running"),
        )
    }

    suspend fun setFlags(flags: Int) {
        exec(false, "flags", "set", flags.toString())
    }

    suspend fun resetFlags() {
        exec(false, "flags", "reset")
    }

    /** Runs in its own root shell: it takes about a minute and must not block the shared one. */
    suspend fun bench(stable: Boolean): ToolkitBenchResult {
        val output = if (stable) exec(true, "bench", "--stable") else exec(true, "bench")
        val json = jsonLine(output)
        val rounds = json.getJSONArray("rounds")
        return ToolkitBenchResult(
            kernel = json.getString("kernel"),
            cpu = json.getInt("cpu"),
            mode = json.getString("mode"),
            freqMhz = if (json.isNull("freq_mhz")) null else json.getInt("freq_mhz"),
            iterations = json.getInt("iterations"),
            seccomp = json.getInt("seccomp"),
            rounds = List(rounds.length()) { index ->
                val round = rounds.getJSONObject(index)
                val results = round.getJSONArray("results")
                ToolkitBenchRound(
                    sucompat = round.getBoolean("sucompat"),
                    totalNs = round.getLong("total_ns"),
                    results = List(results.length()) { i ->
                        val sample = results.getJSONObject(i)
                        ToolkitBenchSample(
                            test = sample.getInt("test"),
                            syscall = sample.getString("syscall"),
                            ns = sample.getLong("ns"),
                            tracked = sample.getBoolean("tracked"),
                        )
                    },
                )
            },
        )
    }
}
