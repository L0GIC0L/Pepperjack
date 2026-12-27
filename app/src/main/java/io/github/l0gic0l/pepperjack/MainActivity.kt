package io.github.l0gic0l.pepperjack

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.createLifecycleAwareWindowRecomposer
import io.github.l0gic0l.pepperjack.ui.PepperjackApp
import io.github.l0gic0l.pepperjack.ui.motion.AnimationSpeed
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    /** A netlist another app asked us to open (ACTION_VIEW), waiting to be imported. */
    private val pendingImport = MutableStateFlow<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handleIntent(intent)
        val container = (application as PepperjackApplication).container

        AnimationSpeed.refresh(this)
        val app = @Composable { PepperjackApp(container, pendingImport) }
        // The same recomposer setContent would make, except that animations run at the app's own speed.
        if (AnimationSpeed.inWindow) setContent(window.decorView.createLifecycleAwareWindowRecomposer(AnimationSpeed, lifecycle), app) else setContent(content = app)
    }

    override fun onStart() {
        super.onStart()
        AnimationSpeed.refresh(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) intent.data?.let { pendingImport.value = it }
    }
}
