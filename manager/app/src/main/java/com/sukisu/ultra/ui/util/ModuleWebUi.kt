package com.sukisu.ultra.ui.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.sukisu.ultra.data.model.Module
import com.sukisu.ultra.data.script.ScriptPackage
import com.sukisu.ultra.ui.screen.module.ShortcutType
import com.sukisu.ultra.ui.util.module.Shortcut
import com.sukisu.ultra.ui.webui.WebUIActivity
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.zip.ZipInputStream

/**
 * The one way to open a module's WebUI from inside the manager, ported from
 * KernelSU-Next 580930094's `moduleWebUiIntent` refactor but keeping
 * ZephyrSU's URI form: [Shortcut.buildShortcutUri] (`ksu://webui?id=...`
 * plus the intent token), which is what [WebUIActivity] reads. KernelSU-Next's
 * `kernelsu://webui/<id>` data and id/name extras are not used here.
 */
fun moduleWebUiIntent(context: Context, moduleId: String): Intent =
    Intent(context, WebUIActivity::class.java)
        .setData(Shortcut.buildShortcutUri(moduleId, ShortcutType.WebUI))

/**
 * Which just-installed module the flash screen should offer a WebUI button
 * for: the last one installed (in install order) that is actually live with
 * a WebUI. Mirrors the module list's own gate (`hasWebUi && enabled &&
 * !remove`) and also excludes a pending `update`, whose WebUI is not the
 * version that would open. Null when none qualify (the Close action stays).
 */
internal fun selectHotInstalledWebUiModuleId(
    installedModuleIds: List<String>,
    modules: List<Module>,
): String? {
    val byId = modules.associateBy { it.id }
    return installedModuleIds.asReversed().firstOrNull { id ->
        byId[id]?.let { it.hasWebUi && it.enabled && !it.remove && !it.update } == true
    }
}

/**
 * Reads only `module.prop`'s id from a module ZIP, or null if it cannot be
 * read or is not a valid module id. The flash screen captures ids before
 * installing because a successfully installed ZIP may be auto-deleted
 * afterwards, leaving nothing to read the id from.
 *
 * Skipped entries are drained within the same byte budget
 * [ScriptPackage.readOneshotManifest] uses, so entries before module.prop
 * cannot be a ZIP bomb.
 */
internal fun readModuleIdFromZip(context: Context, uri: Uri): String? {
    val input = try {
        context.contentResolver.openInputStream(uri)
    } catch (e: Exception) {
        null
    } ?: return null
    return try {
        ZipInputStream(ScriptPackage.bounded(input, ScriptPackage.MAX_ZIP_BYTES)).use { zip ->
            val buf = ByteArray(8192)
            var skipped = 0L
            for (i in 0 until ScriptPackage.MAX_ENTRIES) {
                val entry = zip.nextEntry ?: break
                val name = try {
                    ScriptPackage.normalizeEntryName(entry.name)
                } catch (e: Exception) {
                    return@use null
                }
                if (name == ScriptPackage.MODULE_PROP && !entry.isDirectory) {
                    val props = ScriptPackage.parseModuleProp(
                        readLimited(zip, ScriptPackage.MAX_PROP_BYTES).toString(Charsets.UTF_8)
                    )
                    val id = props["id"].orEmpty().trim()
                    return@use id.takeIf { ScriptPackage.isValidModuleId(it) }
                }
                while (true) {
                    val n = zip.read(buf)
                    if (n == -1) break
                    skipped += n
                    if (skipped > ScriptPackage.MAX_TOTAL_BYTES) return@use null
                }
            }
            null
        }
    } catch (e: IOException) {
        null
    } catch (e: IllegalArgumentException) {
        null
    }
}

private fun readLimited(input: InputStream, limit: Int): ByteArray {
    val out = ByteArrayOutputStream()
    val buf = ByteArray(8192)
    while (true) {
        val n = input.read(buf)
        if (n == -1) break
        out.write(buf, 0, n)
        if (out.size() > limit) throw IOException("Entry exceeds $limit bytes")
    }
    return out.toByteArray()
}
