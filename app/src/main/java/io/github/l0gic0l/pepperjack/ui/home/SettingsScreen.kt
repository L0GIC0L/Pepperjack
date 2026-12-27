package io.github.l0gic0l.pepperjack.ui.home

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.l0gic0l.pepperjack.AppContainer
import io.github.l0gic0l.pepperjack.data.Settings
import io.github.l0gic0l.pepperjack.data.UiPrefs
import io.github.l0gic0l.pepperjack.sim.EngineStatus
import io.github.l0gic0l.pepperjack.ui.settings.SettingsActions
import io.github.l0gic0l.pepperjack.ui.settings.SettingsPages
import io.github.l0gic0l.pepperjack.ui.settings.settingsPages
import kotlinx.coroutines.launch

/** Settings; [open] is the page on show, if any. */
@Composable
fun SettingsScreen(container: AppContainer, settings: Settings, open: String?, onOpen: (String?) -> Unit) {
    val scope = rememberCoroutineScope()
    val repo = container.settings
    val look by repo.look.collectAsStateWithLifecycle()
    val engine by produceState<EngineStatus?>(null) { value = container.engine.status() }
    val uriHandler = LocalUriHandler.current
    var asking by rememberSaveable { mutableStateOf(false) }
    val pages = settingsPages(
        look, settings, engine,
        SettingsActions(
            look = repo::changeLook,
            grid = { scope.launch { repo.setShowGrid(it) } },
            liveHint = { scope.launch { repo.setLiveHint(it) } },
            dialect = { scope.launch { repo.setDialect(it) } },
            about = { uriHandler.openUri("https://github.com/l0gic0l/pepperjack") },
            resetLook = { asking = true },
        ),
    )
    SettingsPages(pages, open, onOpen)
    if (asking) AlertDialog(
        onDismissRequest = { asking = false },
        icon = { Icon(Icons.Rounded.RestartAlt, contentDescription = null) },
        title = { Text("Reset look and motion?") },
        text = { Text("Puts colors, contrast, corners and motion back to their defaults. Your circuits, models and other settings stay.") },
        confirmButton = { TextButton({ repo.changeLook { UiPrefs() }; asking = false }) { Text("Reset") } },
        dismissButton = { TextButton({ asking = false }) { Text("Cancel") } },
    )
}
