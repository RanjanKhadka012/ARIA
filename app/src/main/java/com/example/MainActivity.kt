package com.example

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.configureAppCheck
import com.example.service.AriaOverlayService
import com.example.ui.AriaAppShell
import com.example.ui.AriaViewModel
import com.example.ui.theme.AriaTheme

data class IncomingSharePayload(
    val text: String? = null,
    val imageUri: Uri? = null
)

class MainActivity : ComponentActivity() {
    private val incomingLaunchAction = mutableStateOf<String?>(null)
    private val incomingSharePayload = mutableStateOf<IncomingSharePayload?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Must configure Firebase App Check with launch intent before any Firebase.ai calls
        configureAppCheck(this, intent)
        handleIncomingIntent(intent)
        enableEdgeToEdge()
        setContent {
            val vm: AriaViewModel = viewModel()
            val prefs by vm.preferences.collectAsStateWithLifecycle()
            val actionToDispatch = incomingLaunchAction.value
            val shareToDispatch = incomingSharePayload.value
            LaunchedEffect(actionToDispatch) {
                if (!actionToDispatch.isNullOrBlank()) {
                    vm.onExternalLaunchIntent(actionToDispatch)
                    incomingLaunchAction.value = null
                }
            }
            LaunchedEffect(shareToDispatch) {
                if (shareToDispatch != null) {
                    vm.onIncomingShare(shareToDispatch.text, shareToDispatch.imageUri)
                    incomingSharePayload.value = null
                }
            }
            AriaTheme(themeMode = prefs.themeMode) {
                AriaAppShell(vm = vm)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.action == Intent.ACTION_SEND) {
            val type = intent.type.orEmpty()
            if (type.startsWith("image/")) {
                val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                val caption = intent.getStringExtra(Intent.EXTRA_TEXT)
                if (uri != null) {
                    incomingSharePayload.value = IncomingSharePayload(text = caption, imageUri = uri)
                    return
                }
            } else if (type.startsWith("text/")) {
                val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim()
                val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)?.trim()
                val combined = listOfNotNull(
                    subject?.takeIf { it.isNotBlank() },
                    sharedText?.takeIf { it.isNotBlank() }
                ).joinToString("\n")
                if (combined.isNotBlank()) {
                    incomingSharePayload.value = IncomingSharePayload(text = combined, imageUri = null)
                    return
                }
            }
        }
        incomingLaunchAction.value = resolveLaunchAction(intent)
    }

    private fun resolveLaunchAction(intent: Intent?): String? {
        if (intent == null) return null
        val explicit = intent.getStringExtra(AriaOverlayService.EXTRA_LAUNCH_ACTION)
        if (!explicit.isNullOrBlank()) return explicit
        return when (intent.action) {
            Intent.ACTION_ASSIST,
            Intent.ACTION_VOICE_COMMAND,
            AriaOverlayService.ACTION_VOICE_COMMAND -> AriaOverlayService.LAUNCH_ACTION_VOICE
            AriaOverlayService.ACTION_CHECK_ASSIGNMENTS -> AriaOverlayService.LAUNCH_ACTION_CANVAS
            AriaOverlayService.ACTION_NEW_TASK -> AriaOverlayService.LAUNCH_ACTION_NEW_TASK
            else -> null
        }
    }
}
