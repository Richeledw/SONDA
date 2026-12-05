package com.ytmrs.android.downloads

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadDao {
    @Query("SELECT * FROM downloads ORDER BY downloadedAtMs DESC")
    fun observeAll(): Flow<List<DownloadedTrackEntity>>

    @Query("SELECT COALESCE(SUM(sizeBytes), 0) FROM downloads")
    fun observeTotalBytes(): Flow<Long>

    @Query("SELECT * FROM downloads WHERE videoId = :videoId LIMIT 1")
    suspend fun getById(videoId: String): DownloadedTrackEntity?

    @Query("SELECT * FROM downloads")
    suspend fun getAllOnce(): List<DownloadedTrackEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DownloadedTrackEntity)

    @Query("DELETE FROM downloads WHERE videoId = :videoId")
    suspend fun deleteById(videoId: String)

    @Query("DELETE FROM downloads")
    suspend fun deleteAll()
}
