package com.videotagger.app.data

import com.videotagger.app.DefaultGalleryPaletteId
import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Database
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Upsert
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "folder_sources")
data class FolderSourceEntity(
    @PrimaryKey val uri: String,
    val name: String
)

@Entity(tableName = "folder_rules", primaryKeys = ["sourceUri", "folderUri"], indices = [Index("sourceUri")])
data class FolderRuleEntity(
    val sourceUri: String,
    val folderUri: String,
    val included: Boolean
)

@Entity(tableName = "playback_positions")
data class PlaybackPositionEntity(@PrimaryKey val videoUri: String, val positionMs: Long)

@Entity(tableName = "shorts_watched")
data class ShortsWatchedEntity(@PrimaryKey val videoUri: String, val watchedAt: Long)

@Entity(tableName = "folder_playback_settings")
data class FolderPlaybackSettingsEntity(@PrimaryKey val sourceUri: String, val autoplayMode: String = "NEXT")

@Entity(tableName = "player_preferences")
data class PlayerPreferencesEntity(
    @PrimaryKey val id: Int = 1,
    val brightnessSwipe: Boolean = false,
    val volumeSwipe: Boolean = false,
    val horizontalSeek: Boolean = true,
    val doubleTapSeek: Boolean = true,
    @ColumnInfo(defaultValue = "10") val doubleTapSeconds: Int = 10,
    @ColumnInfo(defaultValue = "0") val volumeWarning: Boolean = false,
    @ColumnInfo(defaultValue = "80") val volumeWarningThreshold: Int = 80,
    @ColumnInfo(defaultValue = "0") val disableWarningWhenHeadphones: Boolean = false,
    @ColumnInfo(defaultValue = "''") val playerControlVisibility: String = "",
    @ColumnInfo(defaultValue = "0") val smartProtectionEnabled: Boolean = false,
    @ColumnInfo(defaultValue = "0.45") val smartProtectionConfidence: Float = 0.6f,
    @ColumnInfo(defaultValue = "250") val smartProtectionSamplingIntervalMs: Int = 250,
    @ColumnInfo(defaultValue = "NULL") val smartProtectionAnusConfidence: Float? = null,
    @ColumnInfo(defaultValue = "NULL") val smartProtectionNudeBreastsConfidence: Float? = null,
    @ColumnInfo(defaultValue = "NULL") val smartProtectionNippleConfidence: Float? = null,
    @ColumnInfo(defaultValue = "NULL") val smartProtectionPenisConfidence: Float? = null,
    @ColumnInfo(defaultValue = "NULL") val smartProtectionVaginaConfidence: Float? = null,
    @ColumnInfo(defaultValue = "'ML_KIT'") val smartProtectionFaceDetector: String = "ML_KIT",
    @ColumnInfo(defaultValue = "0.9") val smartProtectionPuryFiThreshold: Float = 0.9f,
    @ColumnInfo(defaultValue = "'belly_exposed,belly_covered,buttocks_exposed,buttocks_covered,female_breast_exposed,female_breast_covered,female_genitalia_exposed,female_genitalia_covered,male_genitalia_exposed,male_genitalia_covered,male_breast_exposed,male_breast_covered,feet_exposed,feet_covered,armpits_exposed,armpits_covered,anus_exposed,anus_covered'") val smartProtectionPuryFiCategories: String = "belly_exposed,belly_covered,buttocks_exposed,buttocks_covered,female_breast_exposed,female_breast_covered,female_genitalia_exposed,female_genitalia_covered,male_genitalia_exposed,male_genitalia_covered,male_breast_exposed,male_breast_covered,feet_exposed,feet_covered,armpits_exposed,armpits_covered,anus_exposed,anus_covered",
    @ColumnInfo(defaultValue = "1") val protectAnus: Boolean = true,
    @ColumnInfo(defaultValue = "1") val protectNudeBreasts: Boolean = true,
    @ColumnInfo(defaultValue = "1") val protectNipple: Boolean = true,
    @ColumnInfo(defaultValue = "1") val protectPenis: Boolean = true,
    @ColumnInfo(defaultValue = "1") val protectVagina: Boolean = true,
    @ColumnInfo(defaultValue = "1") val protectFace: Boolean = true,
    @ColumnInfo(defaultValue = "1") val protectFemaleFace: Boolean = true,
    @ColumnInfo(defaultValue = "1") val protectMaleFace: Boolean = true,
    @ColumnInfo(defaultValue = "15") val smartProtectionFacePadding: Int = 15,
    @ColumnInfo(defaultValue = "0") val smartProtectionBodyPadding: Int = 0,
    @ColumnInfo(defaultValue = "'SOLID'") val smartProtectionCensorStyle: String = "SOLID",
    @ColumnInfo(defaultValue = "'ACCURATE'") val smartProtectionAreaMode: String = "ACCURATE",
    @ColumnInfo(defaultValue = "75") val smartProtectionCensorIntensity: Int = 75,
    @ColumnInfo(defaultValue = "75") val smartProtectionBlurIntensity: Int = 75,
    @ColumnInfo(defaultValue = "75") val smartProtectionPixelIntensity: Int = 75,
    @ColumnInfo(defaultValue = "-16777216") val smartProtectionCensorColor: Int = -16777216,
    @ColumnInfo(defaultValue = "''") val smartProtectionCustomImagePath: String = "",
    @ColumnInfo(defaultValue = "'SINGLE'") val smartProtectionCustomImageMode: String = "SINGLE",
    @ColumnInfo(defaultValue = "''") val smartProtectionCustomImageFolderUri: String = "",
    @ColumnInfo(defaultValue = "'MANUAL'") val smartProtectionCustomImageRotation: String = "MANUAL",
    @ColumnInfo(defaultValue = "15") val smartProtectionCustomImageIntervalSeconds: Int = 15,
    @ColumnInfo(defaultValue = "100") val smartProtectionCustomImageScale: Int = 100,
    @ColumnInfo(defaultValue = "0") val smartProtectionCustomImagePadding: Int = 0,
    @ColumnInfo(defaultValue = "100") val smartProtectionCustomImageOpacity: Int = 100,
    @ColumnInfo(defaultValue = "''") val smartProtectionCustomImagePaths: String = "",
    @ColumnInfo(defaultValue = "'FIT'") val smartProtectionCustomImageFit: String = "FIT",
    @ColumnInfo(defaultValue = "1") val smartProtectionCustomImageAutoRotate: Boolean = true,
    @ColumnInfo(defaultValue = "0") val smartProtectionPerformanceOverlay: Boolean = false,
    @ColumnInfo(defaultValue = "0") val smartProtectionBorderEnabled: Boolean = false,
    @ColumnInfo(defaultValue = "-1") val smartProtectionBorderColor: Int = -1,
    @ColumnInfo(defaultValue = "4") val smartProtectionBorderWidth: Int = 4,
    @ColumnInfo(defaultValue = "0") val smartProtectionReverseMode: Boolean = false,
    @ColumnInfo(defaultValue = "1") val showPlayerFileName: Boolean = true,
    @ColumnInfo(defaultValue = "0") val showPlayerSourceFolder: Boolean = false,
    @ColumnInfo(defaultValue = "1") val showPlayerTags: Boolean = true,
    @ColumnInfo(defaultValue = "1") val showPlayerMetadata: Boolean = true,
    @ColumnInfo(defaultValue = "1") val showPlayerProgress: Boolean = true
)

@Entity(tableName = "smart_protection_lock")
data class SmartProtectionLockEntity(
    @PrimaryKey val id: Int = 1,
    val active: Boolean,
    val timerMode: String,
    val durationMs: Long,
    val remainingMs: Long,
    val expiresAtEpochMs: Long?,
    val passwordSalt: String,
    val passwordHash: String,
    val configurationJson: String,
    val customImagePath: String = "",
    @ColumnInfo(defaultValue = "0") val lastElapsedRealtimeMs: Long = 0L,
    @ColumnInfo(defaultValue = "-1") val bootCount: Int = -1
)

@Entity(tableName = "shorts_preferences")
data class ShortsPreferencesEntity(
    @PrimaryKey val id: Int = 1,
    val maxDurationMs: Long = 60000L,
    val orientation: String = "VERTICAL",
    val excludeWatched: Boolean = true,
    @ColumnInfo(defaultValue = "0") val shuffle: Boolean = false,
    @ColumnInfo(defaultValue = "'FIT'") val scaling: String = "FIT",
    @ColumnInfo(defaultValue = "''") val resolutionFilters: String = ""
)

@Entity(tableName = "gallery_preferences")
data class GalleryPreferencesEntity(
    @PrimaryKey val id: Int = 1,
    val automaticTagsEnabled: Boolean = true,
    val automaticResolutionTags: Boolean = true,
    val automaticOrientationTags: Boolean = true,
    val automaticAudioTags: Boolean = true,
    @ColumnInfo(defaultValue = "1") val automaticAspectRatioTags: Boolean = true,
    val showGridFilename: Boolean = true,
    val showGridDuration: Boolean = true,
    @ColumnInfo(defaultValue = "0") val showPreviewResolutionBadge: Boolean = false,
    @ColumnInfo(defaultValue = "1500") val fastScrollHideDelayMs: Int = 1500,
    @ColumnInfo(defaultValue = "0") val fastScrollAlwaysVisible: Boolean = false,
    @ColumnInfo(defaultValue = "'GRID'") val defaultLayout: String = "GRID",
    @ColumnInfo(defaultValue = "'NAME_ASC'") val sortOrder: String = "NAME_ASC",
    @ColumnInfo(defaultValue = "1") val showGridInformation: Boolean = true,
    @ColumnInfo(defaultValue = "0") val showGridModifiedDate: Boolean = false,
    val showGridResolution: Boolean = false,
    val showGridSize: Boolean = false,
    val gridColumns: Int = 0,
    val thumbnailSizeDp: Int = 96,
    val gridSpacingDp: Int = 6,
    val thumbnailRadiusDp: Int = 12,
    val accentName: String = DefaultGalleryPaletteId,
    val amoledBlack: Boolean = false,
    val density: String = "COMFORTABLE"
)

@Entity(tableName = "shorts_filter_rules", primaryKeys = ["targetType", "targetId"])
data class ShortsFilterRuleEntity(val targetType: String, val targetId: String, val included: Boolean)

@Entity(tableName = "videos", indices = [Index("sourceUri")])
data class VideoEntity(
    @PrimaryKey val uri: String,
    val sourceUri: String,
    val sourceName: String,
    val name: String,
    val modified: Long,
    val size: Long,
    val durationMs: Long? = null,
    val width: Int? = null,
    val height: Int? = null,
    val hasAudio: Boolean? = null,
    val aspectRatio: Float? = null,
    @ColumnInfo(defaultValue = "''") val automaticTags: String = "",
    val parentUri: String? = null,
    val contentHash: String? = null,
    val available: Boolean = true,
    val mimeType: String? = null,
    val bitrate: Int? = null,
    val frameRate: Float? = null,
    @ColumnInfo(defaultValue = "0") val hidden: Boolean = false,
    val videoCodec: String? = null,
    val audioCodec: String? = null,
    val audioBitrate: Int? = null
)

@Entity(tableName = "tags", indices = [Index(value = ["name"], unique = true)])
data class TagEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(collate = ColumnInfo.NOCASE) val name: String
)

@Entity(
    tableName = "video_tag_cross_ref",
    primaryKeys = ["videoUri", "tagId"],
    foreignKeys = [
        ForeignKey(entity = VideoEntity::class, parentColumns = ["uri"], childColumns = ["videoUri"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = TagEntity::class, parentColumns = ["id"], childColumns = ["tagId"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [Index("tagId")]
)
data class VideoTagCrossRef(
    val videoUri: String,
    val tagId: Long
)

@Dao
interface FolderSourceDao {
    @Query("SELECT * FROM folder_sources ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<FolderSourceEntity>>

    @Query("SELECT * FROM folder_sources ORDER BY name COLLATE NOCASE")
    suspend fun getAll(): List<FolderSourceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(source: FolderSourceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(sources: List<FolderSourceEntity>)

    @Query("DELETE FROM folder_sources WHERE uri = :uri")
    suspend fun delete(uri: String)
}

@Dao
interface FolderRuleDao {
    @Query("SELECT * FROM folder_rules")
    suspend fun getAll(): List<FolderRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: FolderRuleEntity)

    @Query("DELETE FROM folder_rules WHERE sourceUri = :sourceUri AND folderUri = :folderUri")
    suspend fun delete(sourceUri: String, folderUri: String)

    @Query("DELETE FROM folder_rules WHERE sourceUri = :sourceUri")
    suspend fun deleteForSource(sourceUri: String)
}

@Dao
interface PlaybackPositionDao {
    @Query("SELECT * FROM playback_positions")
    fun observeAll(): Flow<List<PlaybackPositionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(position: PlaybackPositionEntity)

    @Query("SELECT * FROM playback_positions WHERE videoUri = :videoUri LIMIT 1")
    suspend fun get(videoUri: String): PlaybackPositionEntity?

    @Query("DELETE FROM playback_positions WHERE videoUri = :videoUri")
    suspend fun delete(videoUri: String)
}

@Dao
interface ShortsDao {
    @Query("SELECT * FROM shorts_watched")
    fun observeWatched(): Flow<List<ShortsWatchedEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun markWatched(item: ShortsWatchedEntity)

    @Query("SELECT * FROM shorts_watched WHERE videoUri = :videoUri LIMIT 1")
    suspend fun getWatched(videoUri: String): ShortsWatchedEntity?

    @Query("DELETE FROM shorts_watched")
    suspend fun resetWatched()

    @Query("DELETE FROM shorts_watched WHERE videoUri = :videoUri")
    suspend fun deleteWatched(videoUri: String)

    @Query("SELECT * FROM shorts_preferences WHERE id = 1")
    fun observePreferences(): Flow<ShortsPreferencesEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun savePreferences(preferences: ShortsPreferencesEntity)

    @Query("SELECT * FROM shorts_filter_rules")
    fun observeRules(): Flow<List<ShortsFilterRuleEntity>>

    @Query("SELECT * FROM shorts_filter_rules")
    suspend fun getAllRules(): List<ShortsFilterRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveRule(rule: ShortsFilterRuleEntity)

    @Query("DELETE FROM shorts_filter_rules WHERE targetType = :type AND targetId = :id")
    suspend fun clearRule(type: String, id: String)
}

@Dao
interface PlayerPreferencesDao {
    @Query("SELECT * FROM player_preferences WHERE id = 1")
    fun observe(): Flow<PlayerPreferencesEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(preferences: PlayerPreferencesEntity)
}

@Dao
interface SmartProtectionLockDao {
    @Query("SELECT * FROM smart_protection_lock WHERE id = 1")
    suspend fun get(): SmartProtectionLockEntity?

    @Query("SELECT * FROM smart_protection_lock WHERE id = 1")
    fun observe(): Flow<SmartProtectionLockEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(lock: SmartProtectionLockEntity)

    @Query("DELETE FROM smart_protection_lock WHERE id = 1")
    suspend fun clear()
}

@Dao
interface GalleryPreferencesDao {
    @Query("SELECT * FROM gallery_preferences WHERE id = 1")
    fun observe(): Flow<GalleryPreferencesEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(preferences: GalleryPreferencesEntity)
}

@Dao
interface FolderPlaybackSettingsDao {
    @Query("SELECT * FROM folder_playback_settings")
    suspend fun getAll(): List<FolderPlaybackSettingsEntity>

    @Query("SELECT * FROM folder_playback_settings")
    fun observeAll(): Flow<List<FolderPlaybackSettingsEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(settings: FolderPlaybackSettingsEntity)

    @Query("DELETE FROM folder_playback_settings WHERE sourceUri = :sourceUri")
    suspend fun delete(sourceUri: String)
}

@Dao
interface VideoDao {
    @Query("SELECT * FROM videos")
    suspend fun getAll(): List<VideoEntity>

    @Query("SELECT * FROM videos WHERE uri = :uri LIMIT 1")
    suspend fun getByUri(uri: String): VideoEntity?

    @Query("DELETE FROM videos WHERE uri = :uri")
    suspend fun deleteByUri(uri: String)

    @Query("UPDATE videos SET contentHash = :contentHash WHERE uri = :uri")
    suspend fun updateContentHash(uri: String, contentHash: String?)

    @Query("UPDATE videos SET hidden = :hidden WHERE uri = :uri")
    suspend fun setHidden(uri: String, hidden: Boolean)

    @Query("SELECT * FROM videos WHERE available = 1 ORDER BY name COLLATE NOCASE")
    fun observeAvailable(): Flow<List<VideoEntity>>

    @Upsert
    suspend fun upsertAll(videos: List<VideoEntity>)

    @Query("UPDATE videos SET available = 0")
    suspend fun markAllUnavailable()

    @Query("UPDATE videos SET available = 0 WHERE sourceUri = :sourceUri")
    suspend fun markSourceUnavailable(sourceUri: String)

    @Query("UPDATE videos SET available = 1 WHERE uri IN (:uris)")
    suspend fun markAvailable(uris: List<String>)

    @Transaction
    suspend fun reconcileScan(videos: List<VideoEntity>, scannedUris: List<String>) {
        markAllUnavailable()
        if (videos.isNotEmpty()) upsertAll(videos.map { it.copy(available = true) })
        scannedUris.chunked(500).forEach { batch -> if (batch.isNotEmpty()) markAvailable(batch) }
    }
}

@Dao
interface TagDao {
    @Query("SELECT * FROM tags ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<TagEntity>>

    @Query("SELECT * FROM tags ORDER BY name COLLATE NOCASE")
    suspend fun getAll(): List<TagEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(tag: TagEntity): Long

    @Query("UPDATE tags SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String): Int

    @Query("DELETE FROM tags WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM video_tag_cross_ref")
    fun observeAssignments(): Flow<List<VideoTagCrossRef>>

    @Query("SELECT * FROM video_tag_cross_ref")
    suspend fun getAllAssignments(): List<VideoTagCrossRef>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAssignments(assignments: List<VideoTagCrossRef>)

    @Query("DELETE FROM video_tag_cross_ref WHERE videoUri = :videoUri AND tagId IN (:tagIds)")
    suspend fun removeAssignments(videoUri: String, tagIds: List<Long>)

    @Query("SELECT tagId FROM video_tag_cross_ref WHERE videoUri = :videoUri")
    suspend fun getAssignedTagIds(videoUri: String): List<Long>

    @Query("DELETE FROM video_tag_cross_ref WHERE videoUri = :videoUri")
    suspend fun deleteAssignmentsForVideo(videoUri: String)

    @Transaction
    suspend fun editAssignments(videoUris: List<String>, tagIds: List<Long>, add: Boolean) {
        if (add) {
            insertAssignments(videoUris.flatMap { videoUri -> tagIds.map { tagId -> VideoTagCrossRef(videoUri, tagId) } })
        } else if (tagIds.isNotEmpty()) {
            videoUris.forEach { removeAssignments(it, tagIds) }
        }
    }
}

@Database(
    entities = [FolderSourceEntity::class, FolderRuleEntity::class, VideoEntity::class, TagEntity::class, VideoTagCrossRef::class, VideoSourceEntity::class,
        PlaybackPositionEntity::class, ShortsWatchedEntity::class, FolderPlaybackSettingsEntity::class,
        PlayerPreferencesEntity::class, SmartProtectionLockEntity::class, ShortsPreferencesEntity::class, ShortsFilterRuleEntity::class, GalleryPreferencesEntity::class],
    version = 41,
    exportSchema = false
)
abstract class GalleryDatabase : RoomDatabase() {
    abstract fun folderSourceDao(): FolderSourceDao
    abstract fun folderRuleDao(): FolderRuleDao
    abstract fun playbackPositionDao(): PlaybackPositionDao
    abstract fun shortsDao(): ShortsDao
    abstract fun playerPreferencesDao(): PlayerPreferencesDao
    abstract fun smartProtectionLockDao(): SmartProtectionLockDao
    abstract fun galleryPreferencesDao(): GalleryPreferencesDao
    abstract fun folderPlaybackSettingsDao(): FolderPlaybackSettingsDao
    abstract fun videoSourceDao(): VideoSourceDao
    abstract fun videoDao(): VideoDao
    abstract fun tagDao(): TagDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE videos ADD COLUMN durationMs INTEGER")
                db.execSQL("ALTER TABLE videos ADD COLUMN width INTEGER")
                db.execSQL("ALTER TABLE videos ADD COLUMN height INTEGER")
                db.execSQL("ALTER TABLE videos ADD COLUMN hasAudio INTEGER")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE videos ADD COLUMN aspectRatio REAL")
                db.execSQL("ALTER TABLE videos ADD COLUMN automaticTags TEXT NOT NULL DEFAULT ''")
                db.execSQL("CREATE TABLE IF NOT EXISTS folder_rules (sourceUri TEXT NOT NULL, folderUri TEXT NOT NULL, included INTEGER NOT NULL, PRIMARY KEY(sourceUri, folderUri))")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_folder_rules_sourceUri ON folder_rules(sourceUri)")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS playback_positions (videoUri TEXT NOT NULL, positionMs INTEGER NOT NULL, PRIMARY KEY(videoUri))")
                db.execSQL("CREATE TABLE IF NOT EXISTS shorts_watched (videoUri TEXT NOT NULL, watchedAt INTEGER NOT NULL, PRIMARY KEY(videoUri))")
                db.execSQL("CREATE TABLE IF NOT EXISTS folder_playback_settings (sourceUri TEXT NOT NULL, autoplayMode TEXT NOT NULL, PRIMARY KEY(sourceUri))")
                db.execSQL("CREATE TABLE IF NOT EXISTS player_preferences (id INTEGER NOT NULL, brightnessSwipe INTEGER NOT NULL, volumeSwipe INTEGER NOT NULL, horizontalSeek INTEGER NOT NULL, doubleTapSeek INTEGER NOT NULL, PRIMARY KEY(id))")
                db.execSQL("CREATE TABLE IF NOT EXISTS shorts_preferences (id INTEGER NOT NULL, maxDurationMs INTEGER NOT NULL, orientation TEXT NOT NULL, excludeWatched INTEGER NOT NULL, PRIMARY KEY(id))")
                db.execSQL("CREATE TABLE IF NOT EXISTS shorts_filter_rules (targetType TEXT NOT NULL, targetId TEXT NOT NULL, included INTEGER NOT NULL, PRIMARY KEY(targetType, targetId))")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE videos ADD COLUMN parentUri TEXT")
                db.execSQL("ALTER TABLE videos ADD COLUMN contentHash TEXT")
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN showPlayerFileName INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN showPlayerSourceFolder INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN showPlayerTags INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN showPlayerMetadata INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN showPlayerProgress INTEGER NOT NULL DEFAULT 1")
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN doubleTapSeconds INTEGER NOT NULL DEFAULT 10")
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN volumeWarning INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN volumeWarningThreshold INTEGER NOT NULL DEFAULT 80")
                db.execSQL("ALTER TABLE shorts_preferences ADD COLUMN shuffle INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE shorts_preferences ADD COLUMN scaling TEXT NOT NULL DEFAULT 'FIT'")
                db.execSQL("CREATE TABLE IF NOT EXISTS gallery_preferences (id INTEGER NOT NULL, automaticTagsEnabled INTEGER NOT NULL, automaticResolutionTags INTEGER NOT NULL, automaticOrientationTags INTEGER NOT NULL, automaticAudioTags INTEGER NOT NULL, showGridFilename INTEGER NOT NULL, showGridDuration INTEGER NOT NULL, showGridResolution INTEGER NOT NULL, showGridSize INTEGER NOT NULL, gridColumns INTEGER NOT NULL, thumbnailSizeDp INTEGER NOT NULL, gridSpacingDp INTEGER NOT NULL, thumbnailRadiusDp INTEGER NOT NULL, accentName TEXT NOT NULL, amoledBlack INTEGER NOT NULL, density TEXT NOT NULL, PRIMARY KEY(id))")
            }
        }
        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE videos ADD COLUMN mimeType TEXT")
                db.execSQL("ALTER TABLE videos ADD COLUMN bitrate INTEGER")
                db.execSQL("ALTER TABLE videos ADD COLUMN frameRate REAL")
            }
        }
        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE videos ADD COLUMN hidden INTEGER NOT NULL DEFAULT 0")
            }
        }
        private val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE videos ADD COLUMN videoCodec TEXT")
                db.execSQL("ALTER TABLE videos ADD COLUMN audioCodec TEXT")
                db.execSQL("ALTER TABLE videos ADD COLUMN audioBitrate INTEGER")
            }
        }
        private val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE gallery_preferences ADD COLUMN showGridInformation INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE gallery_preferences ADD COLUMN showGridModifiedDate INTEGER NOT NULL DEFAULT 0")
            }
        }
        private val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE shorts_preferences ADD COLUMN resolutionFilters TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE gallery_preferences ADD COLUMN showPreviewResolutionBadge INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE gallery_preferences ADD COLUMN fastScrollHideDelayMs INTEGER NOT NULL DEFAULT 1500")
                db.execSQL("ALTER TABLE gallery_preferences ADD COLUMN fastScrollAlwaysVisible INTEGER NOT NULL DEFAULT 0")
            }
        }
        private val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE gallery_preferences ADD COLUMN automaticAspectRatioTags INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE gallery_preferences ADD COLUMN defaultLayout TEXT NOT NULL DEFAULT 'GRID'")
                db.execSQL("ALTER TABLE gallery_preferences ADD COLUMN sortOrder TEXT NOT NULL DEFAULT 'NAME_ASC'")
            }
        }
        private val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN disableWarningWhenHeadphones INTEGER NOT NULL DEFAULT 0")
            }
        }
        private val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN playerControlVisibility TEXT NOT NULL DEFAULT ''")
            }
        }
        private val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN smartProtectionEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN smartProtectionConfidence REAL NOT NULL DEFAULT 0.45")
            }
        }
        private val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN protectAnus INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN protectMakeLove INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN protectNipple INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN protectPenis INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN protectVagina INTEGER NOT NULL DEFAULT 1")
            }
        }
        private val MIGRATION_17_18 = object : Migration(17, 18) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN smartProtectionCensorStyle TEXT NOT NULL DEFAULT 'SOLID'")
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN smartProtectionCensorIntensity INTEGER NOT NULL DEFAULT 75")
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN smartProtectionCensorColor INTEGER NOT NULL DEFAULT -16777216")
            }
        }
        private val MIGRATION_18_19 = object : Migration(18, 19) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN smartProtectionCustomImagePath TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN smartProtectionCustomImageScale INTEGER NOT NULL DEFAULT 100")
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN smartProtectionCustomImagePadding INTEGER NOT NULL DEFAULT 0")
            }
        }
        private val MIGRATION_19_20 = object : Migration(19, 20) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN smartProtectionReverseMode INTEGER NOT NULL DEFAULT 0")
            }
        }
        private val MIGRATION_20_21 = object : Migration(20, 21) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN smartProtectionAnusConfidence REAL DEFAULT NULL")
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN smartProtectionMakeLoveConfidence REAL DEFAULT NULL")
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN smartProtectionNippleConfidence REAL DEFAULT NULL")
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN smartProtectionPenisConfidence REAL DEFAULT NULL")
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN smartProtectionVaginaConfidence REAL DEFAULT NULL")
            }
        }
        private val MIGRATION_21_22 = object : Migration(21, 22) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN protectFace INTEGER NOT NULL DEFAULT 1")
            }
        }
        private val MIGRATION_22_23 = object : Migration(22, 23) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN smartProtectionAreaMode TEXT NOT NULL DEFAULT 'ACCURATE'")
            }
        }
        private val MIGRATION_23_24 = object : Migration(23, 24) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN smartProtectionCustomImageOpacity INTEGER NOT NULL DEFAULT 100")
            }
        }
        private val MIGRATION_24_25 = object : Migration(24, 25) {
            override fun migrate(db: SupportSQLiteDatabase) {
                data class Column(val name: String, val type: String, val notNull: Boolean, val defaultValue: String?, val primaryKey: Boolean)
                val columns = ArrayList<Column>()
                db.query("PRAGMA table_info(`player_preferences`)").use { cursor ->
                    val nameIndex = cursor.getColumnIndexOrThrow("name")
                    val typeIndex = cursor.getColumnIndexOrThrow("type")
                    val notNullIndex = cursor.getColumnIndexOrThrow("notnull")
                    val defaultIndex = cursor.getColumnIndexOrThrow("dflt_value")
                    val primaryKeyIndex = cursor.getColumnIndexOrThrow("pk")
                    while (cursor.moveToNext()) {
                        val name = cursor.getString(nameIndex)
                        if (name == "protectMakeLove" || name == "smartProtectionMakeLoveConfidence") continue
                        columns += Column(name, cursor.getString(typeIndex), cursor.getInt(notNullIndex) != 0,
                            if (cursor.isNull(defaultIndex)) null else cursor.getString(defaultIndex), cursor.getInt(primaryKeyIndex) != 0)
                    }
                }
                check(columns.any { it.name == "id" && it.primaryKey }) { "player_preferences table is missing its primary key" }
                val definitions = columns.joinToString(", ") { column ->
                    val name = "`${column.name.replace("`", "``")}`"
                    buildString {
                        append(name).append(' ').append(column.type)
                        if (column.notNull) append(" NOT NULL")
                        column.defaultValue?.let { append(" DEFAULT ").append(it) }
                        if (column.primaryKey) append(" PRIMARY KEY")
                    }
                }
                val columnNames = columns.joinToString(", ") { "`${it.name.replace("`", "``")}`" }
                db.execSQL("CREATE TABLE `player_preferences_new` ($definitions)")
                db.execSQL("INSERT INTO `player_preferences_new` ($columnNames) SELECT $columnNames FROM `player_preferences`")
                db.execSQL("DROP TABLE `player_preferences`")
                db.execSQL("ALTER TABLE `player_preferences_new` RENAME TO `player_preferences`")
            }
        }
        private val MIGRATION_25_26 = object : Migration(25, 26) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN smartProtectionNudeBreastsConfidence REAL DEFAULT NULL")
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN protectNudeBreasts INTEGER NOT NULL DEFAULT 1")
            }
        }
        private val MIGRATION_26_27 = object : Migration(26, 27) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN smartProtectionCustomImageMode TEXT NOT NULL DEFAULT 'SINGLE'")
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN smartProtectionCustomImageFolderUri TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN smartProtectionCustomImageRotation TEXT NOT NULL DEFAULT 'MANUAL'")
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN smartProtectionCustomImageIntervalSeconds INTEGER NOT NULL DEFAULT 15")
            }
        }
        private val MIGRATION_27_28 = object : Migration(27, 28) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN smartProtectionSamplingIntervalMs INTEGER NOT NULL DEFAULT 400")
            }
        }
        private val MIGRATION_28_29 = object : Migration(28, 29) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN smartProtectionFaceDetector TEXT NOT NULL DEFAULT 'ML_KIT'")
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN smartProtectionPuryFiThreshold REAL NOT NULL DEFAULT 0.9")
            }
        }

        private val MIGRATION_29_30 = object : Migration(29, 30) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Move installs still on the old 0.45 default to the PuryFi default; custom values are kept.
                db.execSQL("UPDATE player_preferences SET smartProtectionConfidence = 0.9 WHERE smartProtectionConfidence = 0.45")
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN smartProtectionPuryFiCategories TEXT NOT NULL DEFAULT 'belly_exposed,belly_covered,buttocks_exposed,buttocks_covered,female_breast_exposed,female_breast_covered,female_genitalia_exposed,female_genitalia_covered,male_genitalia_exposed,male_genitalia_covered,male_breast_exposed,male_breast_covered,feet_exposed,feet_covered,armpits_exposed,armpits_covered,anus_exposed,anus_covered'")
            }
        }

        private val MIGRATION_30_31 = object : Migration(30, 31) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Test default is 0.60; installs still on the previous 0.90 default move to it.
                db.execSQL("UPDATE player_preferences SET smartProtectionConfidence = 0.6 WHERE smartProtectionConfidence = 0.9")
            }
        }

        private val MIGRATION_31_32 = object : Migration(31, 32) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN protectFemaleFace INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN protectMaleFace INTEGER NOT NULL DEFAULT 1")
            }
        }

        private val MIGRATION_32_33 = object : Migration(32, 33) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Inference is now about 70 ms on the CPU, so the default sampling interval drops from 400 to 250 ms.
                db.execSQL("UPDATE player_preferences SET smartProtectionSamplingIntervalMs = 250 WHERE smartProtectionSamplingIntervalMs = 400")
            }
        }

        private val MIGRATION_33_34 = object : Migration(33, 34) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN smartProtectionFacePadding INTEGER NOT NULL DEFAULT 15")
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN smartProtectionBodyPadding INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_34_35 = object : Migration(34, 35) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN smartProtectionBorderEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN smartProtectionBorderColor INTEGER NOT NULL DEFAULT -1")
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN smartProtectionBorderWidth INTEGER NOT NULL DEFAULT 4")
            }
        }

        private val MIGRATION_35_36 = object : Migration(35, 36) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS smart_protection_lock (id INTEGER NOT NULL, active INTEGER NOT NULL, timerMode TEXT NOT NULL, durationMs INTEGER NOT NULL, remainingMs INTEGER NOT NULL, expiresAtEpochMs INTEGER, passwordSalt TEXT NOT NULL, passwordHash TEXT NOT NULL, configurationJson TEXT NOT NULL, customImagePath TEXT NOT NULL, PRIMARY KEY(id))")
            }
        }

        private val MIGRATION_36_37 = object : Migration(36, 37) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE smart_protection_lock ADD COLUMN lastElapsedRealtimeMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE smart_protection_lock ADD COLUMN bootCount INTEGER NOT NULL DEFAULT -1")
            }
        }

        private val MIGRATION_37_38 = object : Migration(37, 38) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS video_sources (videoKey TEXT NOT NULL, sourceUrl TEXT NOT NULL, origin TEXT NOT NULL, recordedAt INTEGER NOT NULL, PRIMARY KEY(videoKey))")
            }
        }

        private val MIGRATION_38_39 = object : Migration(38, 39) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN smartProtectionBlurIntensity INTEGER NOT NULL DEFAULT 75")
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN smartProtectionPixelIntensity INTEGER NOT NULL DEFAULT 75")
            }
        }

        private val MIGRATION_39_40 = object : Migration(39, 40) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN smartProtectionCustomImagePaths TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN smartProtectionCustomImageFit TEXT NOT NULL DEFAULT 'FIT'")
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN smartProtectionCustomImageAutoRotate INTEGER NOT NULL DEFAULT 1")
            }
        }

        private val MIGRATION_40_41 = object : Migration(40, 41) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE player_preferences ADD COLUMN smartProtectionPerformanceOverlay INTEGER NOT NULL DEFAULT 0")
            }
        }

        @Volatile private var instance: GalleryDatabase? = null

        fun get(context: Context): GalleryDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                GalleryDatabase::class.java,
                "gallery-library.db"
            ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15, MIGRATION_15_16, MIGRATION_16_17, MIGRATION_17_18, MIGRATION_18_19, MIGRATION_19_20, MIGRATION_20_21, MIGRATION_21_22, MIGRATION_22_23, MIGRATION_23_24, MIGRATION_24_25, MIGRATION_25_26, MIGRATION_26_27, MIGRATION_27_28, MIGRATION_28_29, MIGRATION_29_30, MIGRATION_30_31, MIGRATION_31_32, MIGRATION_32_33, MIGRATION_33_34, MIGRATION_34_35, MIGRATION_35_36, MIGRATION_36_37, MIGRATION_37_38, MIGRATION_38_39, MIGRATION_39_40, MIGRATION_40_41).build().also { instance = it }
        }
    }
}

/** Intensity that applies to the censor style currently selected (blur, pixelation, or the shared value). */
fun PlayerPreferencesEntity.activeCensorIntensity(): Int = when (smartProtectionCensorStyle) {
    "BLUR" -> smartProtectionBlurIntensity
    "PIXELATE" -> smartProtectionPixelIntensity
    else -> smartProtectionCensorIntensity
}

/** Image files used by the Multiple images censor source, in saved order. */
fun PlayerPreferencesEntity.customImagePathList(): List<String> =
    smartProtectionCustomImagePaths.split('\n').filter { it.isNotBlank() }

/** Stores [value] in the intensity field that belongs to the selected censor style. */
fun PlayerPreferencesEntity.withActiveCensorIntensity(value: Int): PlayerPreferencesEntity {
    val v = value.coerceIn(1, 200)
    return when (smartProtectionCensorStyle) {
        "BLUR" -> copy(smartProtectionBlurIntensity = v)
        "PIXELATE" -> copy(smartProtectionPixelIntensity = v)
        else -> copy(smartProtectionCensorIntensity = v)
    }
}
