package com.sukisu.ultra.ui.screen.bootflash

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sukisu.ultra.ui.screen.kerneltools.KernelTool
import com.sukisu.ultra.ui.screen.kerneltools.KernelToolPanel
import com.sukisu.ultra.ui.screen.kerneltools.KernelToolTitle
import com.sukisu.ultra.R
import com.sukisu.ultra.ui.LocalUiMode
import com.sukisu.ultra.ui.UiMode
import com.sukisu.ultra.ui.component.material.ExpressiveScaffold
import com.sukisu.ultra.ui.component.material.TopBarBackButton
import com.sukisu.ultra.ui.component.material.expressiveTopAppBarColors
import com.sukisu.ultra.ui.navigation3.LocalNavigator
import com.sukisu.ultra.ui.navigation3.Route
import com.sukisu.ultra.ui.screen.flash.FlashIt
import com.sukisu.ultra.ui.theme.MiuixSkinMaterialTheme
import com.sukisu.ultra.ui.util.getFileName
import kotlinx.coroutines.delay

private const val CONFIRM_COUNTDOWN = 5

// Direct boot image flashing, ported from MidoriSU (midori01/KernelSU, c565a8a).
// MidoriSU offers it as an install method; here it is a separate tool so the
// existing install screen stays as it is.
@Composable
fun BootFlashScreen() {
    // Material page; the Miuix skin provides no Material theme (see MiuixSkinMaterialTheme).
    when (LocalUiMode.current) {
        UiMode.Material -> BootFlashContent()
        UiMode.Miuix -> MiuixSkinMaterialTheme { BootFlashContent() }
    }
}

@Composable
private fun BootFlashContent() {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    var imageUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var imageName by rememberSaveable { mutableStateOf<String?>(null) }
    var showConfirm by rememberSaveable { mutableStateOf(false) }

    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == Activity.RESULT_OK) {
            it.data?.data?.let { uri ->
                imageUri = uri
                imageName = uri.getFileName(context) ?: uri.lastPathSegment
            }
        }
    }

    if (showConfirm) {
        var countdown by remember { mutableIntStateOf(CONFIRM_COUNTDOWN) }
        LaunchedEffect(Unit) {
            while (countdown > 0) {
                delay(1000)
                countdown--
            }
        }
        AlertDialog(
            onDismissRequest = { showConfirm = false },
            title = { Text(stringResource(R.string.flash_boot_img_confirm_title)) },
            text = { Text(stringResource(R.string.flash_boot_img_confirm_message, imageName ?: "")) },
            confirmButton = {
                TextButton(
                    enabled = countdown == 0,
                    onClick = {
                        showConfirm = false
                        imageUri?.let { uri -> navigator.push(Route.Flash(FlashIt.FlashBootImg(uri))) }
                    },
                ) {
                    Text(
                        if (countdown > 0) stringResource(R.string.flash_boot_img_confirm_countdown, countdown)
                        else stringResource(R.string.flash_boot_img_confirm_flash)
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirm = false }) { Text(stringResource(android.R.string.cancel)) }
            },
        )
    }

    ExpressiveScaffold(
        topBar = {
            TopAppBar(
                title = { KernelToolTitle(KernelTool.BootFlash) { Text(stringResource(R.string.flash_boot_img)) } },
                navigationIcon = { TopBarBackButton(onClick = { navigator.pop() }) },
                colors = expressiveTopAppBarColors(),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.flash_boot_img_warning),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(16.dp),
                )
            }
            Spacer(Modifier.height(16.dp))
            KernelToolPanel(
                modifier = Modifier.fillMaxWidth(),
                innerPadding = PaddingValues(16.dp),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = imageName ?: stringResource(R.string.flash_boot_img_none_selected),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            // A device without a file picker app throws here.
                            try {
                                pickImage.launch(Intent(Intent.ACTION_GET_CONTENT).apply {
                                    type = "*/*"
                                    putExtra(
                                        Intent.EXTRA_MIME_TYPES,
                                        arrayOf("application/octet-stream", "application/x-raw-disk-image", "application/x-disk-image", "*/*")
                                    )
                                    addCategory(Intent.CATEGORY_OPENABLE)
                                })
                            } catch (_: Exception) {
                                Toast.makeText(context, R.string.flash_boot_img_no_picker, Toast.LENGTH_LONG).show()
                            }
                        },
                    ) {
                        Text(stringResource(R.string.flash_boot_img_select))
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Button(
                modifier = Modifier.fillMaxWidth(),
                enabled = imageUri != null,
                onClick = { showConfirm = true },
            ) {
                Text(stringResource(R.string.flash_boot_img_confirm_flash))
            }
        }
    }
}
