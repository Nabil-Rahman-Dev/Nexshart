package com.nabil.nexshart

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.nabil.nexshart.ui.NexShaRTApp
import com.nabil.nexshart.ui.NexShaRTViewModel

class MainActivity : ComponentActivity() {
    private var pairUri by mutableStateOf<String?>(null)
    private var sharedUris by mutableStateOf<List<Uri>>(emptyList())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as NexShaRTApplication
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return NexShaRTViewModel(app, app.container) as T
            }
        }
        val viewModel = ViewModelProvider(this, factory)[NexShaRTViewModel::class.java]

        // Not on recreation (rotation etc.), so the same link or share is not handled twice.
        if (savedInstanceState == null) {
            readIntent(intent)
            // Without this, Android 13+ hides the transfer progress notification.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1)
            }
        }

        setContent {
            NexShaRTApp(
                viewModel = viewModel,
                initialPairUri = pairUri,
                initialSharedUris = sharedUris,
                onPairUriHandled = { pairUri = null },
                onSharedUrisHandled = { sharedUris = emptyList() }
            )
        }
    }

    // launchMode is singleTop: links and shares arriving while the app is open land here.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readIntent(intent)
    }

    private fun readIntent(intent: Intent?) {
        pairUri = extractPairUri(intent)
        sharedUris = extractSharedUris(intent)
    }

    private fun extractPairUri(intent: Intent?): String? {
        if (intent?.action == Intent.ACTION_VIEW && intent.data?.scheme == "nexshart") {
            return intent.data?.toString()
        }
        return null
    }

    @Suppress("DEPRECATION")
    private fun extractSharedUris(intent: Intent?): List<Uri> {
        if (intent == null) return emptyList()
        return when (intent.action) {
            Intent.ACTION_SEND -> {
                val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                listOfNotNull(uri)
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val list = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
                }
                list.orEmpty()
            }
            else -> emptyList()
        }
    }
}
