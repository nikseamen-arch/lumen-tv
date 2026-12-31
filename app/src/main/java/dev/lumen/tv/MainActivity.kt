package dev.lumen.tv

import android.content.ActivityNotFoundException
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import dev.lumen.tv.model.HomeEffect
import dev.lumen.tv.ui.HomeScreen
import dev.lumen.tv.ui.HomeViewModel
import dev.lumen.tv.ui.theme.LumenTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var showingCrash = false
    private val viewModel: HomeViewModel by viewModels()

    private val pickImage = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@registerForActivityResult
        runCatching {
            contentResolver.takePersistableUriPermission(
                uri,
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
        viewModel.setCustomHero(uri.toString())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        CrashScreen.install(this)
        super.onCreate(savedInstanceState)
        showingCrash = CrashScreen.showIfCrashed(this)
        if (showingCrash) return
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    viewModel.onBack()
                }
            },
        )
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.effects.collect { effect ->
                    when (effect) {
                        is HomeEffect.OpenIntent -> open(effect.intent)
                        HomeEffect.PickImage -> pickImage.launch(arrayOf("image/*"))
                    }
                }
            }
        }
        setContent {
            LumenTheme {
                HomeScreen(viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (!showingCrash) viewModel.onHostResume()
    }

    override fun onPause() {
        if (!showingCrash) viewModel.onHostPause()
        super.onPause()
    }

    private fun open(intent: android.content.Intent) {
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            viewModel.fail(getString(R.string.action_failed))
        } catch (_: SecurityException) {
            viewModel.fail(getString(R.string.action_failed))
        }
    }
}
