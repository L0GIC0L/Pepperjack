package io.github.l0gic0l.pepperjack.ui

import android.graphics.Color
import android.net.Uri
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.withStarted
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import io.github.l0gic0l.pepperjack.AppContainer
import io.github.l0gic0l.pepperjack.data.CrashReporter
import io.github.l0gic0l.pepperjack.data.Settings
import io.github.l0gic0l.pepperjack.ui.adaptive.Fold
import io.github.l0gic0l.pepperjack.ui.adaptive.LocalFold
import io.github.l0gic0l.pepperjack.ui.adaptive.rememberFold
import io.github.l0gic0l.pepperjack.ui.common.CrashReportDialog
import io.github.l0gic0l.pepperjack.ui.common.displayName
import io.github.l0gic0l.pepperjack.ui.common.importNetlist
import io.github.l0gic0l.pepperjack.ui.common.isModelFile
import io.github.l0gic0l.pepperjack.ui.common.readBytes
import io.github.l0gic0l.pepperjack.ui.editor.EditorScreen
import io.github.l0gic0l.pepperjack.ui.home.HomeScreen
import io.github.l0gic0l.pepperjack.ui.home.OnlineModelsScreen
import io.github.l0gic0l.pepperjack.ui.motion.AnimationSpeed
import io.github.l0gic0l.pepperjack.ui.motion.Screens
import io.github.l0gic0l.pepperjack.ui.motion.screen
import io.github.l0gic0l.pepperjack.ui.symbols.SymbolEditorScreen
import io.github.l0gic0l.pepperjack.ui.theme.LocalDark
import io.github.l0gic0l.pepperjack.ui.theme.PepperjackTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

@Serializable
data object HomeRoute

@Serializable
data class EditorRoute(val circuitId: String)

/** The online model library; from a part's model picker, [partKind] filters for models that fit it. */
@Serializable
data class OnlineModelsRoute(val partKind: String? = null)

/** Edits [symbolId], or makes a new symbol for [subckt] from library [file]. */
@Serializable
data class SymbolEditorRoute(val symbolId: String? = null, val file: String? = null, val subckt: String? = null)

/** The whole app in the look chosen in Settings. */
@Composable
fun PepperjackApp(container: AppContainer, pendingImport: MutableStateFlow<Uri?>, fold: Fold = rememberFold()) {
    val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = container.settings.initial)
    val look by container.settings.look.collectAsStateWithLifecycle()
    SideEffect { AnimationSpeed.user = look.motionSpeed.factor }
    PepperjackTheme(look) {
        SystemBars()
        CompositionLocalProvider(LocalFold provides fold) { AppScreens(container, settings, pendingImport) }
    }
}

/** Android picks the color of the icons in its bars by its own theme, which is not always the app's. */
@Composable
private fun SystemBars() {
    val dark = LocalDark.current
    val activity = LocalActivity.current as? ComponentActivity
    DisposableEffect(activity, dark) {
        val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        activity?.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
        onDispose {}
    }
}

@Composable
private fun AppScreens(container: AppContainer, settings: Settings, pendingImport: MutableStateFlow<Uri?>) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val incoming by pendingImport.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()

    // Screens open from async work (saving a new circuit, an import). Navigating while the
    // activity is stopped leaves the new destination uncomposed, and destroying the activity
    // then crashes inside Navigation, so wait until it is started (or drop it if destroyed).
    fun open(route: Any) {
        scope.launch {
            runCatching { lifecycle.withStarted { navController.navigate(route) } }
        }
    }

    LaunchedEffect(incoming) {
        val uri = incoming ?: return@LaunchedEffect
        pendingImport.value = null
        val name = runCatching { displayName(context, uri) }.getOrDefault("")
        if (isModelFile(name)) {
            runCatching { container.library.add(name, readBytes(context, uri)) }
                .onSuccess { Toast.makeText(context, "Added $name to your model library", Toast.LENGTH_SHORT).show() }
                .onFailure { Toast.makeText(context, it.message ?: "Import failed", Toast.LENGTH_LONG).show() }
            return@LaunchedEffect
        }
        importNetlist(context, container, uri)
            .onSuccess { open(EditorRoute(it)) }
            .onFailure { Toast.makeText(context, it.message ?: "Import failed", Toast.LENGTH_LONG).show() }
    }

    var crashReport by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        crashReport = withContext(Dispatchers.IO) { CrashReporter.pendingReport(context) }
    }
    crashReport?.let { report -> CrashReportDialog(report) { crashReport = null } }

    Screens(navController, HomeRoute) {
        screen<HomeRoute> {
            HomeScreen(
                container = container,
                settings = settings,
                onOpenCircuit = { open(EditorRoute(it)) },
                onEditSymbol = { id, file, subckt -> open(SymbolEditorRoute(id, file, subckt)) },
                onBrowseOnline = { navController.navigate(OnlineModelsRoute()) },
            )
        }
        screen<OnlineModelsRoute> { entry ->
            OnlineModelsScreen(
                container = container,
                partKind = entry.toRoute<OnlineModelsRoute>().partKind,
                onBack = { navController.popBackStack() },
                onEditSymbol = { id, file, subckt -> open(SymbolEditorRoute(id, file, subckt)) },
            )
        }
        screen<SymbolEditorRoute> { entry ->
            val route = entry.toRoute<SymbolEditorRoute>()
            SymbolEditorScreen(
                container = container,
                symbolId = route.symbolId,
                file = route.file,
                subckt = route.subckt,
                onBack = { navController.popBackStack() },
            )
        }
        screen<EditorRoute> { entry ->
            EditorScreen(
                container = container,
                settings = settings,
                circuitId = entry.toRoute<EditorRoute>().circuitId,
                onBack = { navController.popBackStack() },
                onBrowseModels = { navController.navigate(OnlineModelsRoute(it)) },
            )
        }
    }
}
