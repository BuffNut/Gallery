package com.videotagger.app.data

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
    val available: Boolean = true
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
interface VideoDao {
    @Query("SELECT * FROM videos")
    suspend fun getAll(): List<VideoEntity>

    @Query("SELECT * FROM videos WHERE available = 1 ORDER BY name COLLATE NOCASE")
    fun observeAvailable(): Flow<List<VideoEntity>>

    @Upsert
    suspend fun upsertAll(videos: List<VideoEntity>)

    @Query("UPDATE videos SET available = 0")
    suspend fun markAllUnavailable()

    @Query("UPDATE videos SET available = 0 WHERE sourceUri = :sourceUri")
    suspend fun markSourceUnavailable(sourceUri: String)

    @Transaction
    suspend fun reconcileScan(videos: List<VideoEntity>) {
        markAllUnavailable()
        if (videos.isNotEmpty()) upsertAll(videos.map { it.copy(available = true) })
    }
}

@Dao
interface TagDao {
    @Query("SELECT * FROM tags ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<TagEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(tag: TagEntity): Long

    @Query("UPDATE tags SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String): Int

    @Query("DELETE FROM tags WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM video_tag_cross_ref")
    fun observeAssignments(): Flow<List<VideoTagCrossRef>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAssignments(assignments: List<VideoTagCrossRef>)

    @Query("DELETE FROM video_tag_cross_ref WHERE videoUri = :videoUri AND tagId IN (:tagIds)")
    suspend fun removeAssignments(videoUri: String, tagIds: List<Long>)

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
    entities = [FolderSourceEntity::class, VideoEntity::class, TagEntity::class, VideoTagCrossRef::class],
    version = 2,
    exportSchema = false
)
abstract class GalleryDatabase : RoomDatabase() {
    abstract fun folderSourceDao(): FolderSourceDao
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

        @Volatile private var instance: GalleryDatabase? = null

        fun get(context: Context): GalleryDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                GalleryDatabase::class.java,
                "gallery-library.db"
            ).addMigrations(MIGRATION_1_2).build().also { instance = it }
        }
    }
}
