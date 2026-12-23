package com.resona.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "scene_presets")
data class ScenePresetEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val snapshotJson: String,
    val isBuiltIn: Boolean,
    val createdAtMillis: Long
)

@Entity(tableName = "focus_sessions")
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sessionType: String,
    val durationMinutes: Int,
    val sceneName: String,
    val completedAtMillis: Long
)

@Entity(tableName = "custom_sound_sources")
data class CustomSoundSourceEntity(
    @PrimaryKey val id: String,
    val name: String,
    val accentColorHex: Long,
    val paramsJson: String,
    val createdAtMillis: Long
)

@Dao
interface ScenePresetDao {
    @Query("SELECT * FROM scene_presets ORDER BY isBuiltIn DESC, createdAtMillis DESC")
    fun observeAll(): Flow<List<ScenePresetEntity>>

    @Query("SELECT COUNT(*) FROM scene_presets")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ScenePresetEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(entities: List<ScenePresetEntity>)

    @Query("DELETE FROM scene_presets WHERE id = :id AND isBuiltIn = 0")
    suspend fun deleteCustomById(id: String)
}

@Dao
interface FocusSessionDao {
    @Query("SELECT * FROM focus_sessions WHERE completedAtMillis >= :sinceMillis ORDER BY completedAtMillis DESC")
    fun observeSince(sinceMillis: Long): Flow<List<FocusSessionEntity>>

    @Insert
    suspend fun insert(entity: FocusSessionEntity)
}

@Dao
interface CustomSoundSourceDao {
    @Query("SELECT * FROM custom_sound_sources ORDER BY createdAtMillis DESC")
    fun observeAll(): Flow<List<CustomSoundSourceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CustomSoundSourceEntity)

    @Query("DELETE FROM custom_sound_sources WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Database(
    entities = [ScenePresetEntity::class, FocusSessionEntity::class, CustomSoundSourceEntity::class],
    version = 2,
    exportSchema = false
)
abstract class ResonaDatabase : RoomDatabase() {
    abstract fun scenePresetDao(): ScenePresetDao
    abstract fun focusSessionDao(): FocusSessionDao
    abstract fun customSoundSourceDao(): CustomSoundSourceDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `custom_sound_sources` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `accentColorHex` INTEGER NOT NULL,
                        `paramsJson` TEXT NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        @Volatile
        private var instance: ResonaDatabase? = null

        fun getInstance(context: Context): ResonaDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ResonaDatabase::class.java,
                    "resona.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { instance = it }
            }
        }
    }
}
