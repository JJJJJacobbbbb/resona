package com.resona.app

import android.app.Application
import android.content.ComponentName
import android.os.Build
import android.service.quicksettings.TileService
import androidx.glance.appwidget.updateAll
import com.resona.app.di.AppContainer
import com.resona.app.system.ResonaGlanceWidget
import com.resona.app.system.ResonaTileService
import com.resona.app.ui.stage.ResonaOpticalShaderEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicReference

class ResonaApplication : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val syncJobRef = AtomicReference<Job?>(null)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)

        // Pre-compile AGSL shader & wire system widget/tile sync off the main thread for instant cold start
        appScope.launch(Dispatchers.Default) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ResonaOpticalShaderEngine.warmUpShaderOnBackground()
            }
            container.audioController.attachSystemSyncListener {
                val nextJob = appScope.launch {
                    delay(180L)
                    runCatching { ResonaGlanceWidget().updateAll(applicationContext) }
                    runCatching {
                        TileService.requestListeningState(
                            applicationContext,
                            ComponentName(applicationContext, ResonaTileService::class.java)
                        )
                    }
                }
                syncJobRef.getAndSet(nextJob)?.cancel()
            }
        }
    }
}
