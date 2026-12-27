package io.github.l0gic0l.pepperjack.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.DeveloperBoard
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import io.github.l0gic0l.pepperjack.AppContainer
import io.github.l0gic0l.pepperjack.data.Settings
import io.github.l0gic0l.pepperjack.ui.motion.NavigationIcon
import io.github.l0gic0l.pepperjack.ui.motion.ScreenChange

private enum class HomeTab(val label: String, val icon: ImageVector) {
    CIRCUITS("Circuits", Icons.Outlined.DeveloperBoard),
    MODELS("Models", Icons.AutoMirrored.Outlined.LibraryBooks),
    SETTINGS("Settings", Icons.Outlined.Settings),
}

/** Top-level destinations; the navigation suite switches between a bar, rail and drawer by window size. */
@Composable
fun HomeScreen(
    container: AppContainer,
    settings: Settings,
    onOpenCircuit: (String) -> Unit,
    onEditSymbol: SymbolEditorLauncher,
    onBrowseOnline: () -> Unit,
) {
    var tab by rememberSaveable { mutableStateOf(HomeTab.CIRCUITS) }
    /** The page of Settings that is open, if any. */
    var settingsPage by rememberSaveable { mutableStateOf<String?>(null) }
    BackHandler(tab != HomeTab.CIRCUITS) { tab = HomeTab.CIRCUITS }
    NavigationSuiteScaffold(
        navigationSuiteItems = {
            HomeTab.entries.forEach { item ->
                item(
                    selected = tab == item,
                    onClick = {
                        // Settings, touched again, goes back to its list of pages.
                        if (tab == item) settingsPage = null
                        tab = item
                    },
                    icon = { NavigationIcon(item.icon, tab == item, turn = if (item == HomeTab.SETTINGS) 90f else 0f) },
                    label = { Text(item.label) },
                )
            }
        },
    ) {
        ScreenChange(tab) { shown ->
            when (shown) {
                HomeTab.CIRCUITS -> CircuitsScreen(container, onOpenCircuit)
                HomeTab.MODELS -> ModelsScreen(container, onEditSymbol, onBrowseOnline)
                HomeTab.SETTINGS -> SettingsScreen(container, settings, settingsPage, onOpen = { settingsPage = it })
            }
        }
    }
}
