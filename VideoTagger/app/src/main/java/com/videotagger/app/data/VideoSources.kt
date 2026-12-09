package com.videotagger.app.data

import android.net.Uri
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query

/** Where a video came from: the post or page link it was downloaded from. */
@Entity(tableName = "video_sources")
data class VideoSourceEntity(
    @PrimaryKey val videoKey: String,
    val sourceUrl: String,
    val origin: String,
    val recordedAt: Long
)

@Dao
interface VideoSourceDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(source: VideoSourceEntity)

    @Query("SELECT * FROM video_sources WHERE videoKey = :videoKey LIMIT 1")
    suspend fun get(videoKey: String): VideoSourceEntity?
}

object VideoSourceKeys {
    /** MediaStore items are keyed by their numeric id, so the volume name ("external" or "external_primary") does not matter. */
    fun forUri(uri: Uri): String {
        val id = uri.lastPathSegment
        return if (uri.authority == "media" && !id.isNullOrEmpty() && id.all { it.isDigit() }) "media:$id" else uri.toString()
    }

    fun forName(fileName: String): String = "name:$fileName"
}
