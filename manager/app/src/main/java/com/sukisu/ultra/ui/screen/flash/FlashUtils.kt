package com.sukisu.ultra.ui.screen.flash

import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.Parcelable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Adb
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.RemoveModerator
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.parcelize.Parcelize
import com.sukisu.ultra.R
import com.sukisu.ultra.data.backup.BackupKind
import com.sukisu.ultra.data.backup.PreFlashBackup
import com.sukisu.ultra.data.backup.backupResult
import com.sukisu.ultra.data.backup.source.ModuleInstaller
import com.sukisu.ultra.data.repository.SettingsRepositoryImpl
import com.sukisu.ultra.data.repository.isAutoDeleteModuleZipEnabled
import com.sukisu.ultra.ksuApp
import com.sukisu.ultra.ui.util.DownloadDestination
import com.sukisu.ultra.ui.util.FlashResult
import com.sukisu.ultra.ui.util.LkmSelection
import com.sukisu.ultra.ui.util.downloadBoot
import com.sukisu.ultra.ui.util.flashModule
import com.sukisu.ultra.ui.util.getFileName
import com.sukisu.ultra.ui.util.installBoot
import com.sukisu.ultra.ui.util.patchKpmBoot
import com.sukisu.ultra.ui.util.restoreBoot
import com.sukisu.ultra.ui.util.uninstallPermanently
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.time.Duration.Companion.milliseconds

enum class FlashingStatus {
    FLASHING,
    SUCCESS,
    FAILED
}

enum class UninstallType(val icon: ImageVector, val title: Int, val message: Int) {
    TEMPORARY(
        Icons.Rounded.RemoveModerator,
        R.string.settings_uninstall_temporary,
        R.string.settings_uninstall_temporary_message
    ),
    PERMANENT(
        Icons.Rounded.DeleteForever,
        R.string.settings_uninstall_permanent,
        R.string.settings_uninstall_permanent_message
    ),
    RESTORE_STOCK_IMAGE(
        Icons.Rounded.RestartAlt,
        R.string.settings_restore_stock_image,
        R.string.settings_restore_stock_image_message
    ),
    NONE(Icons.Rounded.Adb, 0, 0)
}

@Parcelize
sealed class FlashIt : Parcelable {
    @Parcelize
    data class FlashBoot(
        val boot: Uri? = null,
        val lkm: LkmSelection,
        val ota: Boolean,
        val partition: String? = null,
        val allowShell: Boolean = false,
        val enableAdb: Boolean = false,
        val backup: Boolean = false,
        val blockModules: String = "",
        val spoofRelease: String = "",
        val spoofVersion: String = "",
        val kpmEnabled: Boolean = false,
        val kpmUndo: Boolean = false,
        val kpmBoot: Uri? = null,
    ) : FlashIt()

    @Parcelize
    data class DownloadBoot(
        val url: String,
        val partition: String,
        val lkm: LkmSelection,
        val allowShell: Boolean = false,
        val enableAdb: Boolean = false,
        val backup: Boolean = false,
        val blockModules: String = "",
        val spoofRelease: String = "",
        val spoofVersion: String = "",
        val kpmEnabled: Boolean = false,
        val kpmUndo: Boolean = false,
        val kpmBoot: Uri? = null,
    ) : FlashIt()

    @Parcelize
    data class PatchKpmBoot(val boot: Uri? = null, val undo: Boolean = false) : FlashIt()

    @Parcelize
    data class FlashModules(val uris: List<Uri>) : FlashIt()

    @Parcelize
    data class FlashBootImg(val uri: Uri, val slot: String = "") : FlashIt()

    @Parcelize
    data object FlashRestore : FlashIt()

    @Parcelize
    data object FlashUninstall : FlashIt()
}

fun flashModulesSequentially(
    uris: List<Uri>,
    onStdout: (String) -> Unit,
    onStderr: (String) -> Unit,
    deleteInstalledZips: Boolean = false,
): FlashResult {
    var needsReboot = false
    for (uri in uris) {
        flashModule(uri, onStdout, onStderr, deleteSourceOnSuccess = deleteInstalledZips).apply {
            needsReboot = needsReboot || showReboot
            if (code != 0) {
                return FlashResult(code, err, needsReboot)
            }
        }
    }
    return FlashResult(0, "", needsReboot)
}

fun flashIt(
    flashIt: FlashIt,
    onStdout: (String) -> Unit,
    onStderr: (String) -> Unit
): FlashResult {
    return when (flashIt) {
        is FlashIt.FlashBoot -> installBoot(
            flashIt.boot,
            flashIt.lkm,
            flashIt.ota,
            flashIt.partition,
            flashIt.allowShell,
            flashIt.enableAdb,
            flashIt.backup,
            flashIt.blockModules,
            flashIt.spoofRelease,
            flashIt.spoofVersion,
            onStdout,
            onStderr,
            kpmEnabled = flashIt.kpmEnabled,
            kpmUndo = flashIt.kpmUndo,
            kpmBoot = flashIt.kpmBoot,
        )

        is FlashIt.DownloadBoot -> downloadBoot(
            flashIt.url,
            flashIt.partition,
            flashIt.lkm,
            flashIt.allowShell,
            flashIt.enableAdb,
            flashIt.backup,
            flashIt.blockModules,
            flashIt.spoofRelease,
            flashIt.spoofVersion,
            onStdout,
            onStderr,
            kpmEnabled = flashIt.kpmEnabled,
            kpmUndo = flashIt.kpmUndo,
            kpmBoot = flashIt.kpmBoot,
        )

        is FlashIt.FlashModules -> {
            flashModulesSequentially(
                uris = flashIt.uris,
                onStdout = onStdout,
                onStderr = onStderr,
                deleteInstalledZips = isAutoDeleteModuleZipEnabled(),
            )
        }

        is FlashIt.PatchKpmBoot -> patchKpmBoot(flashIt.boot, onStdout, onStderr, undo = flashIt.undo)
        is FlashIt.FlashBootImg -> flashBootImage(flashIt.uri, flashIt.slot, onStdout, onStderr)
        FlashIt.FlashRestore -> restoreBoot(onStdout, onStderr)
        FlashIt.FlashUninstall -> uninstallPermanently(onStdout, onStderr)
    }
}

/** Kinds of content a flash may overwrite, and therefore should be snapshotted first. */
private fun FlashIt.preliminaryBackupKinds(): Set<BackupKind> = when (this) {
    is FlashIt.FlashBoot -> setOf(BackupKind.BOOT)
    is FlashIt.DownloadBoot -> setOf(BackupKind.BOOT)
    is FlashIt.PatchKpmBoot -> setOf(BackupKind.BOOT)
    is FlashIt.FlashBootImg -> setOf(BackupKind.BOOT)
    is FlashIt.FlashModules -> setOf(BackupKind.MODULE)
    FlashIt.FlashRestore, FlashIt.FlashUninstall -> emptySet()
}

/** Partitions a flash is about to write, so the snapshot can cover them even if not selected. */
private fun FlashIt.overwrittenPartitions(): Set<String> = when (this) {
    is FlashIt.FlashBoot -> setOfNotNull(partition)
    is FlashIt.DownloadBoot -> setOf(partition)
    is FlashIt.FlashBootImg -> setOf("boot")
    else -> emptySet()
}

/**
 * Best-effort pre-flash snapshot (M4.5, ported from FinaSU). Runs before [flashIt] when the
 * "Back up before flashing" setting is on; backup failures must not abort flashing, but coroutine
 * cancellation must still propagate. No-op unless the setting is enabled, so the default flash
 * path is unchanged.
 */
private suspend fun snapshotBeforeFlash(flashIt: FlashIt, onStdout: (String) -> Unit) {
    val kinds = flashIt.preliminaryBackupKinds()
    val settings = SettingsRepositoryImpl()
    if (kinds.isEmpty() || !settings.backupBeforeFlash) return
    if (!settings.backupLocalEnabled) return
    var installers = emptyList<ModuleInstaller>()
    try {
        if (settings.backupModulesEnabled) installers = stageModuleInstallers(flashIt)
        PreFlashBackup(settings = settings).run(
            kinds = kinds,
            extraPartitions = flashIt.overwrittenPartitions(),
            moduleInstallers = installers,
            onLog = onStdout,
            slotSuffix = null,
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        onStdout("Pre-flash backup failed: ${e.message ?: e.toString()}")
    } finally {
        installers.forEach { it.file.delete() }
    }
}

/** Copies selected ZIPs without changing the user's documents; unreadable picks are skipped. */
private suspend fun stageModuleInstallers(flashIt: FlashIt): List<ModuleInstaller> {
    val modules = flashIt as? FlashIt.FlashModules ?: return emptyList()
    if (modules.uris.isEmpty()) return emptyList()
    val created = mutableListOf<File>()
    return try {
        withContext(Dispatchers.IO) {
            modules.uris.mapNotNull { uri ->
                backupResult {
                    val name = uri.getFileName(ksuApp) ?: "module.zip"
                    val file = File.createTempFile("module-installer-", ".zip", ksuApp.cacheDir)
                    created += file
                    try {
                        requireNotNull(ksuApp.contentResolver.openInputStream(uri)) {
                            "Cannot read module archive"
                        }.use { input -> file.outputStream().use { input.copyTo(it) } }
                        ModuleInstaller(file, originalName = name)
                    } catch (t: Throwable) {
                        file.delete()
                        throw t
                    }
                }.getOrNull()
            }
        }
    } catch (t: Throwable) {
        created.forEach { it.delete() }
        throw t
    }
}

/**
 * The upstream FIGlet banner (Standard) ksud prints at the start of a module
 * install (userspace/ksud/src/module.rs) and boot patch (userspace/ksud/src/boot_patch.rs),
 * from userspace/ksud/src/banner. The manager rewrites it to the ZephyrSU banner in the
 * displayed log (and the saved log) so installs still running the old ksud read ZephyrSU;
 * the banner file itself was rebranded too, so new ksud builds print ZephyrSU natively
 * and this becomes a no-op. Matching ignores trailing whitespace; leading whitespace is
 * significant (the "Ultra" block is indented). Only the exact 10-line block is replaced;
 * every other log line passes through untouched.
 */
private val UPSTREAM_BANNER_LINES = listOf(
    " ____        _    _ ____  _   _",
    "/ ___| _   _| | _(_) ___|| | | |",
    "\\___ \\| | | | |/ / \\___ \\| | | |",
    " ___) | |_| |   <| |___) | |_| |",
    "|____/ \\__,_|_|\\_\\_|____/ \\___/",
    "     _   _ _ _",
    "    | | | | | |_ _ __ __ _",
    "    | | | | | __| '__/ _\\ |",
    "    | |_| | | |_| | | (_| |",
    "     \\___/|_|\\__|_|  \\__,_|",
)

private val ZEPHYRSU_BANNER_LINES = listOf(
    " _____          _                ____  _   _",
    "|__  /___ _ __ | |__  _   _ _ __/ ___|| | | |",
    "  / // _ \\ '_ \\| '_ \\| | | | '__\\___ \\| | | |",
    " / /|  __/ |_) | | | | |_| | |   ___) | |_| |",
    "/____\\___| .__/|_| |_|\\__, |_|  |____/ \\___/",
    "         |_|          |___/",
)

private fun replaceUpstreamBanner(log: String): String {
    val lines = log.split("\n")
    if (lines.size < UPSTREAM_BANNER_LINES.size) return log
    val out = lines.toMutableList()
    var i = 0
    while (i + UPSTREAM_BANNER_LINES.size <= out.size) {
        val matches = UPSTREAM_BANNER_LINES.indices.all { j ->
            out[i + j].trimEnd() == UPSTREAM_BANNER_LINES[j]
        }
        if (matches) {
            repeat(UPSTREAM_BANNER_LINES.size) { out.removeAt(i) }
            out.addAll(i, ZEPHYRSU_BANNER_LINES)
            i += ZEPHYRSU_BANNER_LINES.size
        } else {
            i++
        }
    }
    return out.joinToString("\n")
}

@Composable
fun FlashEffect(
    flashIt: FlashIt,
    text: String,
    logContent: StringBuilder,
    onTextUpdate: (String) -> Unit,
    onShowRebootChange: (Boolean) -> Unit,
    onFlashingStatusChange: (FlashingStatus) -> Unit,
    enabled: Boolean = true
) {
    LaunchedEffect(enabled) {
        if (!enabled || text.isNotEmpty()) {
            return@LaunchedEffect
        }
        var currentText = text
        val mainHandler = Handler(Looper.getMainLooper())
        val appendLog: (String) -> Unit = {
            val tempText = "$it\n"
            if (tempText.startsWith("[H[J")) { // clear command
                currentText = tempText.substring(6)
            } else {
                currentText += tempText
            }
            mainHandler.post {
                onTextUpdate(replaceUpstreamBanner(currentText))
            }
            logContent.append(it).append("\n")
        }
        withContext(Dispatchers.IO) {
            // Pre-flash backup snapshot (M4.5); no-op unless the setting is enabled.
            snapshotBeforeFlash(flashIt, onStdout = appendLog)
            flashIt(flashIt, onStdout = appendLog, onStderr = {
                logContent.append(it).append("\n")
            }).apply {
                if (code != 0) {
                    currentText += "Error code: $code.\n $err Please save and check the log.\n"
                    mainHandler.post {
                        onTextUpdate(replaceUpstreamBanner(currentText))
                    }
                }
                if (showReboot) {
                    currentText += "\n\n\n"
                    mainHandler.post {
                        onTextUpdate(replaceUpstreamBanner(currentText))
                        onShowRebootChange(true)
                    }
                }
                mainHandler.post {
                    onFlashingStatusChange(if (code == 0) FlashingStatus.SUCCESS else FlashingStatus.FAILED)
                }
            }
        }
    }
}

fun saveLog(
    logContent: StringBuilder,
    scope: CoroutineScope,
    showMessage: (String) -> Unit
): () -> Unit {
    return {
        scope.launch(Dispatchers.IO) {
            val format = SimpleDateFormat("yyyy-MM-dd-HH-mm-ss", Locale.getDefault())
            val date = format.format(Date())
            // Scoped storage blocks direct File writes to public Downloads;
            // use the MediaStore helper like the kernel flash screen does.
            val fileName = "ZephyrSU_install_log_${date}.log"
            try {
                val destination = DownloadDestination.create(ksuApp, fileName, "text/plain")
                try {
                    destination.openOutputStream().use { stream ->
                        stream.write(
                            replaceUpstreamBanner(logContent.toString())
                                .toByteArray(Charsets.UTF_8)
                        )
                    }
                    destination.publish()
                } catch (e: Exception) {
                    destination.delete()
                    throw e
                }
                withContext(Dispatchers.Main) {
                    showMessage("Log saved to Downloads/$fileName")
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    showMessage("Failed to save log: ${e.message}")
                }
            }
        }
    }
}

private const val JAILBREAK_WARNING_COUNTDOWN = 10

@Composable
fun JailbreakFlashWarningDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    var countdown by remember { mutableIntStateOf(JAILBREAK_WARNING_COUNTDOWN) }

    LaunchedEffect(Unit) {
        while (countdown > 0) {
            delay(1000.milliseconds)
            countdown--
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(android.R.string.dialog_alert_title)) },
        text = {
            Text(
                stringResource(R.string.jailbreak_flash_warning),
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                enabled = countdown == 0
            ) {
                Text(
                    if (countdown > 0)
                        stringResource(R.string.jailbreak_flash_warning_countdown, countdown)
                    else
                        stringResource(R.string.install_next)
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
        }
    )
}
