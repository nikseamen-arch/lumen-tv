package dev.lumen.tv

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import dev.lumen.tv.data.WatchNext
import dev.lumen.tv.model.HomeEffect
import dev.lumen.tv.ui.HomeScreen
import dev.lumen.tv.ui.HomeViewModel
import dev.lumen.tv.ui.theme.LumenTheme
import dev.lumen.tv.util.WakeKeys
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var showingCrash = false
    private val wakeKeys = WakeKeys()
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private var linkInside: Intent? = null
    private val openInside = Runnable {
        linkInside?.let { link -> runCatching { applicationContext.startActivity(link) } }
        linkInside = null
    }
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

    private val askWatchNext = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.onWatchPermission()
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
                        is HomeEffect.OpenInside -> {
                            linkInside = effect.link
                            open(effect.app)
                        }
                        HomeEffect.AskWatchNext -> runCatching { askWatchNext.launch(WatchNext.PERMISSION) }
                            .onFailure { viewModel.onWatchPermission() }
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

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (!showingCrash && intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            cancelInside()
            viewModel.onHome()
        }
    }

    /** Пока видны часы, нажатие только закрывает их. Громкость и питание остаются системе. */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (showingCrash || event.keyCode in SYSTEM_KEYS) return super.dispatchKeyEvent(event)
        val down = event.action == KeyEvent.ACTION_DOWN
        return when (wakeKeys.take(event.keyCode, down, event.repeatCount, viewModel.clock.value)) {
            WakeKeys.Result.Pass -> super.dispatchKeyEvent(event)
            WakeKeys.Result.Eat -> true
            WakeKeys.Result.Close -> {
                viewModel.clock.value = false
                true
            }
        }
    }

    private fun cancelInside() {
        linkInside = null
        handler.removeCallbacks(openInside)
    }

    override fun onStop() {
        super.onStop()
        // Lumen остановлен — значит, экран приложения уже виден
        if (linkInside != null) handler.postDelayed(openInside, 400)
        wakeKeys.reset()
        if (!showingCrash) viewModel.clock.value = false
    }

    private var sampling=false

    private fun measureFrames() {
        if(sampling) return
        sampling=true
        lifecycleScope.launch {
            android.widget.Toast.makeText(this@MainActivity,"Листайте приложения 20 секунд",android.widget.Toast.LENGTH_SHORT).show()
            kotlinx.coroutines.delay(750)
            val worker=android.os.HandlerThread("FrameMonitor").apply { start() }
            val stats=dev.lumen.tv.util.FrameStats(windowManager.defaultDisplay.refreshRate,"${window.decorView.width}×${window.decorView.height}")
            val listener=android.view.Window.OnFrameMetricsAvailableListener { _,frame,_ ->
                if(frame.getMetric(android.view.FrameMetrics.FIRST_DRAW_FRAME)==0L) {
                    fun part(vararg ids:Int)=ids.sumOf { frame.getMetric(it).coerceAtLeast(0L) }
                    val modern=android.os.Build.VERSION.SDK_INT>=31
                    stats.record(
                        ns=part(android.view.FrameMetrics.TOTAL_DURATION),
                        deadline=if(modern) part(android.view.FrameMetrics.DEADLINE) else 0L,
                        code=part(android.view.FrameMetrics.INPUT_HANDLING_DURATION,android.view.FrameMetrics.ANIMATION_DURATION,
                            android.view.FrameMetrics.LAYOUT_MEASURE_DURATION,android.view.FrameMetrics.DRAW_DURATION),
                        output=part(android.view.FrameMetrics.SYNC_DURATION,android.view.FrameMetrics.COMMAND_ISSUE_DURATION),
                        gpu=if(modern) part(android.view.FrameMetrics.GPU_DURATION) else 0L,
                        idle=part(android.view.FrameMetrics.SWAP_BUFFERS_DURATION,android.view.FrameMetrics.UNKNOWN_DELAY_DURATION),
                    )
                }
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
            getSharedPreferences("frames",0).edit().putString("summary",message).putString("details",stats.details()).putString("stages",stats.stages()).apply()
            android.widget.Toast.makeText(this@MainActivity,message,android.widget.Toast.LENGTH_LONG).show()
        }
    }

    override fun onResume() {
        super.onResume()
        cancelInside()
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

    private companion object {
        val SYSTEM_KEYS = setOf(KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_VOLUME_MUTE,
            KeyEvent.KEYCODE_POWER, KeyEvent.KEYCODE_SLEEP, KeyEvent.KEYCODE_HOME)
    }
}
