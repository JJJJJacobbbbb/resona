package com.resona.app.di

import android.content.Context
import com.resona.audio.ResonaAudioController
import com.resona.data.prefs.UserPreferencesRepository
import com.resona.data.repository.CustomSoundRepository
import com.resona.data.repository.ResonaDataFactory
import com.resona.data.repository.SceneRepository
import com.resona.data.repository.SessionRepository

/**
 * Lightweight manual dependency container keeping module wiring explicit,
 * fast to compile, and decoupled from Room implementation details.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val audioController: ResonaAudioController by lazy {
        ResonaAudioController.getInstance(appContext)
    }
    val preferencesRepository: UserPreferencesRepository by lazy {
        UserPreferencesRepository(appContext)
    }
    val sceneRepository: SceneRepository by lazy {
        ResonaDataFactory.createSceneRepository(appContext)
    }
    val sessionRepository: SessionRepository by lazy {
        ResonaDataFactory.createSessionRepository(appContext)
    }
    val customSoundRepository: CustomSoundRepository by lazy {
        ResonaDataFactory.createCustomSoundRepository(appContext)
    }
}
