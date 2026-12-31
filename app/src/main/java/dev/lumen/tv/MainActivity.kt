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
                        HomeEffect.PickImage -> runCatching { pickImage.launch(arrayOf("image/*")) }
                            .onFailure { viewModel.fail(getString(R.string.action_failed)) }
                    }
                }
            }
        }
        setContent {
            LumenTheme {
                HomeScreen(viewModel, ::measureFrames)
            }
        }
    }

    private var sampling=false

    private fun measureFrames() {
        if(sampling) return
        sampling=true
        lifecycleScope.launch {
            android.widget.Toast.makeText(this@MainActivity,"Листайте приложения 20 секунд",android.widget.Toast.LENGTH_SHORT).show()
            kotlinx.coroutines.delay(750)
            val worker=android.os.HandlerThread("FrameMonitor").apply { start() }
            val stats=dev.lumen.tv.util.FrameStats(windowManager.defaultDisplay.refreshRate)
            val listener=android.view.Window.OnFrameMetricsAvailableListener { _,frame,_ ->
                if(frame.getMetric(android.view.FrameMetrics.FIRST_DRAW_FRAME)==0L)
                    stats.record(frame.getMetric(android.view.FrameMetrics.TOTAL_DURATION))
            }
            var attached=false
            try {
                window.addOnFrameMetricsAvailableListener(listener,android.os.Handler(worker.looper))
                attached=true
                kotlinx.coroutines.delay(20000)
            } finally {
                if(attached) window.removeOnFrameMetricsAvailableListener(listener)
                worker.quitSafely()
                sampling=false
            }
            val message=stats.summary()
            getSharedPreferences("frames",0).edit().putString("summary",message).apply()
            android.widget.Toast.makeText(this@MainActivity,message,android.widget.Toast.LENGTH_LONG).show()
        }
    }

    override fun onResume() {
        super.onResume()
        if (!showingCrash) viewModel.onHostResume()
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
