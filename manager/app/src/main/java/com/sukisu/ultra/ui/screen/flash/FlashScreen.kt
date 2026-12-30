package com.sukisu.ultra.ui.screen.flash

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.sukisu.ultra.Natives
import com.sukisu.ultra.R
import com.sukisu.ultra.data.repository.isSoftRebootPreferred
import com.sukisu.ultra.ui.LocalUiMode
import com.sukisu.ultra.ui.UiMode
import com.sukisu.ultra.ui.navigation3.LocalNavigator
import com.sukisu.ultra.ui.navigation3.Route
import com.sukisu.ultra.ui.util.isModulePreflashEnabled
import com.sukisu.ultra.ui.util.moduleWebUiIntent
import com.sukisu.ultra.ui.util.reboot
import java.util.UUID

@Composable
fun FlashScreen(flashIt: FlashIt, onBackEnabledChange: (Boolean) -> Unit) {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // The flash session (execution, log, status, gates) lives in the ViewModel so
    // rotation neither cancels it nor starts it a second time. The saveable visit
    // token identifies this navigation entry across configuration changes; a new
    // entry gets a new token and flashes again. See FlashViewModel.
    val viewModel = viewModel<FlashViewModel>()
    val session by viewModel.state.collectAsStateWithLifecycle()
    val visit = rememberSaveable { UUID.randomUUID().toString() }
    val needJailbreakWarning = (flashIt is FlashIt.FlashBoot || flashIt is FlashIt.FlashBootImg) && Natives.isLateLoadMode
    // Soft reboot keeps the jailbreak and still applies modules
    val softReboot = flashIt is FlashIt.FlashModules && isSoftRebootPreferred()
    val needModulePreflash = remember(flashIt) { flashIt is FlashIt.FlashModules && isModulePreflashEnabled(context) }
    val uiMode = LocalUiMode.current
    val snackbarHost = remember { SnackbarHostState() }
    val webUILauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { }
    val backEnabled = session.flashingStatus != FlashingStatus.FLASHING

    SideEffect { onBackEnabledChange(backEnabled) }
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = !backEnabled,
        onBackCompleted = {},
    )

    fun showMessage(message: String) {
        scope.launch {
            if (uiMode == UiMode.Material) {
                snackbarHost.showSnackbar(message)
            } else {
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    LaunchedEffect(flashIt, visit) {
        viewModel.start(
            flashIt = flashIt,
            visit = visit,
            needJailbreakWarning = needJailbreakWarning,
            needModulePreflash = needModulePreflash,
            context = context,
        )
    }

    // Deliberately leaving (entry gone from the back stack) ends the session,
    // so re-entering the same zip flashes again. Rotation/recreation and
    // being covered by another entry keep the entry on the stack, so coming
    // back from recents still shows this session's result. See FlashViewModel.
    DisposableEffect(viewModel, flashIt) {
        onDispose {
            if (navigator.backStack.none { it == Route.Flash(flashIt) }) {
                viewModel.leave()
            }
        }
    }

    val state = FlashUiState(
        text = session.text,
        showRebootAction = session.showRebootAction,
        flashingStatus = session.flashingStatus,
        showJailbreakWarning = session.jailbreakWarningPending,
        rebootLabelRes = if (softReboot) R.string.reboot_soft else R.string.reboot,
        actionInProgress = session.actionInProgress,
        showPreflashDialog = session.preflashPending,
        preflashResults = session.preflashResults,
        isPreflashInspecting = session.isPreflashInspecting,
        preflashError = session.preflashError,
        webUiModuleId = session.webUiModuleId,
    )
    val actions = FlashScreenActions(
        onBack = dropUnlessResumed { if (backEnabled) navigator.pop() },
        onSaveLog = saveLog(viewModel::logSnapshot, scope) { showMessage(it) },
        onReboot = {
            if (viewModel.tryMarkActionInProgress()) {
                scope.launch {
                    withContext(Dispatchers.IO) {
                        reboot(if (softReboot) "soft_reboot" else "")
                    }
                }
            }
        },
        onClose = dropUnlessResumed { navigator.pop() },
        onOpenWebUi = dropUnlessResumed {
            session.webUiModuleId?.let { webUILauncher.launch(moduleWebUiIntent(context, it)) }
        },
        onConfirmJailbreakWarning = viewModel::confirmJailbreakWarning,
        onDismissJailbreakWarning = dropUnlessResumed { navigator.pop() },
        onConfirmPreflash = viewModel::confirmPreflash,
        onDismissPreflash = dropUnlessResumed { navigator.pop() },
    )

    when (LocalUiMode.current) {
        UiMode.Miuix -> FlashScreenMiuix(state, actions)
        UiMode.Material -> FlashScreenMaterial(state, actions, snackbarHost)
    }
}
