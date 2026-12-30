package com.sukisu.ultra.data.modulebanner

import android.content.Context
import com.sukisu.ultra.data.model.Module
import com.sukisu.ultra.ksuApp
import java.io.File
import org.json.JSONObject

/**
 * The last non-blank metadata the manager saw for one module.
 *
 * Some modules rewrite their own `module.prop` down to near-empty (id only) from
 * their boot scripts, so the next `ksud module list` reports a blank name and
 * Unknown version/author even though the module itself is unchanged. Keeping the
 * last-known-good values in manager storage lets the list keep showing the real
 * name instead of losing it. This is separate from [CustomModuleInfo]: that is a
 * user override and still wins over everything here.
 */
data class LastKnownModuleInfo(
    val name: String = "",
    val version: String = "",
    val author: String = "",
    val description: String = "",
) {
    fun hasAnyInfo(): Boolean =
        name.isNotBlank() || version.isNotBlank() || author.isNotBlank() || description.isNotBlank()

    /** Folds [module]'s current values in, never overwriting a good value with a blank one. */
    fun mergedWith(module: Module): LastKnownModuleInfo = LastKnownModuleInfo(
        name = module.name.takeIf { it.isNotBlank() } ?: name,
        version = module.version.takeIf { it.isKnown() } ?: version,
        author = module.author.takeIf { it.isKnown() } ?: author,
        description = module.description.takeIf { it.isNotBlank() } ?: description,
    )

    /** Fills [module]'s blank/Unknown fields from the stored values. */
    fun restore(module: Module): Module = module.copy(
        name = module.name.ifBlank { name },
        version = if (module.version.isKnown()) module.version else version.ifBlank { module.version },
        author = if (module.author.isKnown()) module.author else author.ifBlank { module.author },
        description = module.description.ifBlank { description },
    )

    fun toJson(): String = JSONObject().apply {
        put("name", name)
        put("version", version)
        put("author", author)
        put("description", description)
    }.toString()

    companion object {
        val Empty = LastKnownModuleInfo()

        fun fromJson(text: String): LastKnownModuleInfo = runCatching {
            val json = JSONObject(text)
            LastKnownModuleInfo(
                name = json.optString("name"),
                version = json.optString("version"),
                author = json.optString("author"),
                description = json.optString("description"),
            )
        }.getOrDefault(Empty)
    }
}

/** Version/author arrive as "Unknown" when `module.prop` has nothing usable. */
private fun String.isKnown(): Boolean = isNotBlank() && this != "Unknown"

/**
 * Persists [LastKnownModuleInfo] per module id as
 * `<filesDir>/module_last_known_info/<key>.json`, mirroring [ModuleCustomInfoStorage].
 *
 * The values survive `module.prop` rewrites and reboots, but live in manager
 * storage: clearing manager data loses them, and a module whose prop was already
 * blank before it was ever listed has nothing stored to restore until a listing
 * (e.g. after reinstall/update) sees its real name again.
 */
class ModuleLastKnownInfoStorage(
    private val context: Context = ksuApp,
) {
    private val dir: File
        get() = File(context.filesDir, DIR_NAME).apply { mkdirs() }

    private fun fileFor(id: String) = File(dir, "${sanitizeModuleKey(id)}.json")

    fun read(id: String): LastKnownModuleInfo? {
        val file = fileFor(id)
        if (!file.isFile) return null
        return LastKnownModuleInfo.fromJson(file.readText()).takeIf { it.hasAnyInfo() }
    }

    fun write(id: String, info: LastKnownModuleInfo) {
        if (!info.hasAnyInfo()) return
        fileFor(id).writeText(info.toJson())
    }

    /** Drops stored entries whose module is no longer installed. */
    fun prune(validIds: Set<String>) {
        // An empty listing usually means the daemon/root was unreachable, not that
        // every module was uninstalled; never wipe the store on that.
        if (validIds.isEmpty()) return
        val validKeys = validIds.mapTo(HashSet(), ::sanitizeModuleKey)
        dir.listFiles()?.forEach { file ->
            if (file.name.removeSuffix(".json") !in validKeys) file.delete()
        }
    }

    /**
     * Records each module's non-blank metadata and restores blank fields from
     * what was stored before, so every consumer of the module list (cards,
     * search, sort, info dialog) sees the same name.
     */
    fun reconcile(modules: List<Module>): List<Module> = synchronized(LOCK) {
        val restored = modules.map { module ->
            val stored = read(module.id) ?: LastKnownModuleInfo.Empty
            val merged = stored.mergedWith(module)
            if (merged != stored) write(module.id, merged)
            merged.restore(module)
        }
        prune(modules.mapTo(HashSet()) { it.id })
        restored
    }

    private companion object {
        const val DIR_NAME = "module_last_known_info"
        val LOCK = Any()
    }
}
