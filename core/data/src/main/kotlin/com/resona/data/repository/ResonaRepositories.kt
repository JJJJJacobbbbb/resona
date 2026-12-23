package com.resona.data.repository

import android.content.Context
import com.resona.data.local.CustomSoundSourceDao
import com.resona.data.local.CustomSoundSourceEntity
import com.resona.data.local.FocusSessionDao
import com.resona.data.local.FocusSessionEntity
import com.resona.data.local.ResonaDatabase
import com.resona.data.local.ScenePresetDao
import com.resona.data.local.ScenePresetEntity
import com.resona.data.model.CuratedPresets
import com.resona.data.model.CustomSoundSource
import com.resona.data.model.FocusSessionRecord
import com.resona.data.model.ScenePreset
import com.resona.dsp.model.EngineSnapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

interface SceneRepository {
    fun observePresets(): Flow<List<ScenePreset>>
    suspend fun ensureSeeded()
    suspend fun saveCustomPreset(name: String, description: String, snapshot: EngineSnapshot): ScenePreset
    suspend fun updateCustomPreset(preset: ScenePreset)
    suspend fun deleteCustomPreset(id: String)
}

class LocalSceneRepository(
    private val dao: ScenePresetDao
) : SceneRepository {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    override fun observePresets(): Flow<List<ScenePreset>> = dao.observeAll().map { entities ->
        entities.mapNotNull { entity ->
            val snapshot = runCatching { json.decodeFromString<EngineSnapshot>(entity.snapshotJson) }.getOrNull()
                ?: return@mapNotNull null
            ScenePreset(
                id = entity.id,
                name = entity.name,
                description = entity.description,
                snapshot = snapshot,
                isBuiltIn = entity.isBuiltIn,
                createdAtMillis = entity.createdAtMillis
            )
        }
    }

    override suspend fun ensureSeeded() {
        if (dao.count() >= CuratedPresets.defaults.size) return
        val entities = CuratedPresets.defaults.map { preset ->
            ScenePresetEntity(
                id = preset.id,
                name = preset.name,
                description = preset.description,
                snapshotJson = json.encodeToString(preset.snapshot),
                isBuiltIn = true,
                createdAtMillis = preset.createdAtMillis
            )
        }
        dao.insertAllIgnore(entities)
    }

    override suspend fun saveCustomPreset(
        name: String,
        description: String,
        snapshot: EngineSnapshot
    ): ScenePreset {
        val preset = ScenePreset(
            id = "custom_${UUID.randomUUID()}",
            name = name.trim(),
            description = description.trim(),
            snapshot = snapshot,
            isBuiltIn = false,
            createdAtMillis = System.currentTimeMillis()
        )
        dao.upsert(
            ScenePresetEntity(
                id = preset.id,
                name = preset.name,
                description = preset.description,
                snapshotJson = json.encodeToString(preset.snapshot),
                isBuiltIn = false,
                createdAtMillis = preset.createdAtMillis
            )
        )
        return preset
    }

    override suspend fun updateCustomPreset(preset: ScenePreset) {
        if (preset.isBuiltIn) return
        dao.upsert(
            ScenePresetEntity(
                id = preset.id,
                name = preset.name.trim(),
                description = preset.description.trim(),
                snapshotJson = json.encodeToString(preset.snapshot),
                isBuiltIn = false,
                createdAtMillis = preset.createdAtMillis
            )
        )
    }

    override suspend fun deleteCustomPreset(id: String) {
        dao.deleteCustomById(id)
    }
}

interface SessionRepository {
    fun observeRecentSessions(days: Int = 7): Flow<List<FocusSessionRecord>>
    suspend fun logSession(sessionType: String, durationMinutes: Int, sceneName: String, completedAtMillis: Long)
}

class LocalSessionRepository(
    private val dao: FocusSessionDao
) : SessionRepository {
    override fun observeRecentSessions(days: Int): Flow<List<FocusSessionRecord>> {
        val since = System.currentTimeMillis() - days.toLong() * 24L * 3600L * 1000L
        return dao.observeSince(since).map { list ->
            list.map {
                FocusSessionRecord(
                    id = it.id,
                    sessionType = it.sessionType,
                    durationMinutes = it.durationMinutes,
                    sceneName = it.sceneName,
                    completedAtMillis = it.completedAtMillis
                )
            }
        }
    }

    override suspend fun logSession(
        sessionType: String,
        durationMinutes: Int,
        sceneName: String,
        completedAtMillis: Long
    ) {
        dao.insert(
            FocusSessionEntity(
                sessionType = sessionType,
                durationMinutes = durationMinutes,
                sceneName = sceneName,
                completedAtMillis = completedAtMillis
            )
        )
    }
}

interface CustomSoundRepository {
    fun observeCustomSounds(): Flow<List<CustomSoundSource>>
    suspend fun saveOrUpdate(source: CustomSoundSource): CustomSoundSource
    suspend fun delete(id: String)
}

class LocalCustomSoundRepository(
    private val dao: CustomSoundSourceDao
) : CustomSoundRepository {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    override fun observeCustomSounds(): Flow<List<CustomSoundSource>> = dao.observeAll().map { list ->
        list.mapNotNull { entity ->
            val params = runCatching { json.decodeFromString<Map<String, Float>>(entity.paramsJson) }.getOrNull()
                ?: return@mapNotNull null
            CustomSoundSource(
                id = entity.id,
                name = entity.name,
                accentColorHex = entity.accentColorHex,
                params = params,
                createdAtMillis = entity.createdAtMillis
            )
        }
    }

    override suspend fun saveOrUpdate(source: CustomSoundSource): CustomSoundSource {
        val normalized = source.copy(
            id = source.id.ifBlank { "csound_${UUID.randomUUID()}" },
            name = source.name.trim().ifBlank { "自制音源" }.take(12)
        )
        dao.upsert(
            CustomSoundSourceEntity(
                id = normalized.id,
                name = normalized.name,
                accentColorHex = normalized.accentColorHex,
                paramsJson = json.encodeToString(normalized.params),
                createdAtMillis = normalized.createdAtMillis
            )
        )
        return normalized
    }

    override suspend fun delete(id: String) {
        dao.deleteById(id)
    }
}

object ResonaDataFactory {
    fun createSceneRepository(context: Context): SceneRepository {
        val db = ResonaDatabase.getInstance(context)
        return LocalSceneRepository(db.scenePresetDao())
    }

    fun createSessionRepository(context: Context): SessionRepository {
        val db = ResonaDatabase.getInstance(context)
        return LocalSessionRepository(db.focusSessionDao())
    }

    fun createCustomSoundRepository(context: Context): CustomSoundRepository {
        val db = ResonaDatabase.getInstance(context)
        return LocalCustomSoundRepository(db.customSoundSourceDao())
    }
}
