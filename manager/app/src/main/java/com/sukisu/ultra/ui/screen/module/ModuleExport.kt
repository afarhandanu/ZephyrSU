package com.sukisu.ultra.ui.screen.module

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.sukisu.ultra.R
import com.sukisu.ultra.data.model.Module
import com.sukisu.ultra.ui.util.module.ModuleExportHelper
import kotlinx.coroutines.launch

/** State of the "export as flashable ZIP" action of one installed module. */
class ModuleExportState(val busy: Boolean, val export: () -> Unit)

/**
 * Exports the installed [module] as a flashable ZIP to a location the user picks.
 * Ported from MidoriSU (midori01/KernelSU, 14f5263).
 */
@Composable
fun rememberModuleExport(module: Module): ModuleExportState {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentModule by rememberUpdatedState(module)
    var busy by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val target = currentModule
        val appContext = context.applicationContext
        busy = true
        scope.launch {
            val result = try {
                ModuleExportHelper.exportModule(appContext, target, uri)
            } finally {
                busy = false
            }
            val message = if (result.isSuccess) {
                appContext.getString(R.string.export_module_success, target.name)
            } else {
                val err = result.exceptionOrNull()?.localizedMessage ?: "Unknown error"
                appContext.getString(R.string.export_module_failed, err)
            }
            Toast.makeText(appContext, message, Toast.LENGTH_LONG).show()
        }
    }
    return ModuleExportState(
        busy = busy,
        export = export@{
            val id = currentModule.id
            if (!ModuleExportHelper.isValidModuleId(id)) {
                Toast.makeText(
                    context,
                    context.getString(R.string.export_module_failed, context.getString(R.string.export_module_invalid_id, id)),
                    Toast.LENGTH_LONG,
                ).show()
                return@export
            }
            val cleanVersion = currentModule.version.replace(Regex("[^a-zA-Z0-9._-]"), "_").trim('_')
            launcher.launch("ZephyrSU_${currentModule.id}_${cleanVersion}.zip")
        },
    )
}
