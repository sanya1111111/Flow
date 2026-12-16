package io.github.aedev.flow.data.local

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
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "watch_history")
data class WatchHistoryEntity(
    @PrimaryKey val videoId: String,
    val title: String,
    val channelName: String,
    val channelId: String,
    val thumbnailUrl: String,
    val duration: Int,
    val viewCount: Long,
    val positionMs: Long,
    val durationMs: Long,
    val timestamp: Long,
    val isShort: Boolean,
    val isMusic: Boolean,
    val watchCount: Int = 1,
    val streamUrl: String = "",
)

@Entity(tableName = "liked_items")
data class LikedItemEntity(
    @PrimaryKey val id: String,
    val title: String,
    val subtitle: String,
    val channelId: String,
    val thumbnailUrl: String,
    val duration: Int,
    val isMusic: Boolean,
    val timestamp: Long,
    val streamUrl: String = "",
)

@Entity(tableName = "saved_shorts")
data class SavedShortEntity(
    @PrimaryKey val id: String,
    val title: String,
    val channelName: String,
    val channelId: String,
    val thumbnailUrl: String,
    val duration: Int,
    val timestamp: Long,
    val streamUrl: String = "",
)

@Entity(tableName = "subscriptions")
data class SubscriptionEntity(
    @PrimaryKey val channelId: String,
    val name: String,
    val thumbnailUrl: String,
    val handle: String = "",
    val subscriberCount: Long = 0L,
    val groupName: String = "All",
    val subscribedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String = "",
    val isWatchLater: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "playlist_items", primaryKeys = ["playlistId", "videoId"])
data class PlaylistItemEntity(
    val playlistId: String,
    val videoId: String,
    val title: String,
    val channelName: String,
    val channelId: String,
    val thumbnailUrl: String,
    val duration: Int,
    val isMusic: Boolean,
    val addedAt: Long = System.currentTimeMillis(),
    val streamUrl: String = "",
)

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey val id: String,
    val title: String,
    val channelName: String,
    val thumbnailUrl: String,
    val duration: Int,
    val isMusic: Boolean,
    val quality: String,
    val localUri: String,
    val progressPercent: Int = 100,
    val downloadedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey val query: String,
    val timestamp: Long = System.currentTimeMillis(),
)

@Entity(tableName = "video_notes")
data class VideoNoteEntity(
    @PrimaryKey(autoGenerate = true) val noteId: Long = 0L,
    val videoId: String,
    val timestampSeconds: Int,
    val text: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Dao
interface FlowDao {
    @Query("SELECT * FROM watch_history ORDER BY timestamp DESC")
    fun observeHistory(): Flow<List<WatchHistoryEntity>>

    @Query("SELECT * FROM watch_history WHERE positionMs > 3000 AND (durationMs <= 0 OR positionMs < durationMs * 0.92) AND isShort = 0 AND isMusic = 0 ORDER BY timestamp DESC LIMIT 12")
    fun observeContinueWatching(): Flow<List<WatchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHistory(entry: WatchHistoryEntity)

    @Query("SELECT * FROM watch_history WHERE videoId = :videoId LIMIT 1")
    suspend fun getHistoryItem(videoId: String): WatchHistoryEntity?

    @Query("DELETE FROM watch_history WHERE videoId = :videoId")
    suspend fun deleteHistoryItem(videoId: String)

    @Query("DELETE FROM watch_history")
    suspend fun clearHistory()

    @Query("SELECT * FROM liked_items WHERE isMusic = 0 ORDER BY timestamp DESC")
    fun observeLikedVideos(): Flow<List<LikedItemEntity>>

    @Query("SELECT * FROM liked_items WHERE isMusic = 1 ORDER BY timestamp DESC")
    fun observeLikedMusic(): Flow<List<LikedItemEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM liked_items WHERE id = :id)")
    fun observeIsLiked(id: String): Flow<Boolean>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLike(item: LikedItemEntity)

    @Query("DELETE FROM liked_items WHERE id = :id")
    suspend fun deleteLike(id: String)

    @Query("SELECT * FROM saved_shorts ORDER BY timestamp DESC")
    fun observeSavedShorts(): Flow<List<SavedShortEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM saved_shorts WHERE id = :id)")
    fun observeIsShortSaved(id: String): Flow<Boolean>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveShort(short: SavedShortEntity)

    @Query("DELETE FROM saved_shorts WHERE id = :id")
    suspend fun unsaveShort(id: String)

    @Query("SELECT * FROM subscriptions ORDER BY subscribedAt DESC")
    fun observeSubscriptions(): Flow<List<SubscriptionEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM subscriptions WHERE channelId = :channelId)")
    fun observeIsSubscribed(channelId: String): Flow<Boolean>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun subscribe(channel: SubscriptionEntity)

    @Query("DELETE FROM subscriptions WHERE channelId = :channelId")
    suspend fun unsubscribe(channelId: String)

    @Query("SELECT * FROM playlists ORDER BY isWatchLater DESC, createdAt DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaylist(playlist: PlaylistEntity)

    @Query("DELETE FROM playlists WHERE id = :playlistId AND isWatchLater = 0")
    suspend fun deletePlaylist(playlistId: String)

    @Query("SELECT * FROM playlist_items WHERE playlistId = :playlistId ORDER BY addedAt DESC")
    fun observePlaylistItems(playlistId: String): Flow<List<PlaylistItemEntity>>

    @Query("SELECT * FROM playlist_items")
    fun observeAllPlaylistItems(): Flow<List<PlaylistItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylistItem(item: PlaylistItemEntity)

    @Query("DELETE FROM playlist_items WHERE playlistId = :playlistId AND videoId = :videoId")
    suspend fun removePlaylistItem(playlistId: String, videoId: String)

    @Query("SELECT * FROM downloads ORDER BY downloadedAt DESC")
    fun observeDownloads(): Flow<List<DownloadEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDownload(item: DownloadEntity)

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun deleteDownload(id: String)

    @Query("SELECT * FROM search_history ORDER BY timestamp DESC LIMIT 20")
    fun observeSearchHistory(): Flow<List<SearchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSearchQuery(entry: SearchHistoryEntity)

    @Query("DELETE FROM search_history WHERE query = :query")
    suspend fun deleteSearchQuery(query: String)

    @Query("DELETE FROM search_history")
    suspend fun clearSearchHistory()

    @Query("SELECT * FROM video_notes WHERE videoId = :videoId ORDER BY timestampSeconds ASC")
    fun observeNotesForVideo(videoId: String): Flow<List<VideoNoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: VideoNoteEntity)

    @Query("DELETE FROM video_notes WHERE noteId = :noteId")
    suspend fun deleteNote(noteId: Long)
}

@Database(
    entities = [
        WatchHistoryEntity::class,
        LikedItemEntity::class,
        SavedShortEntity::class,
        SubscriptionEntity::class,
        PlaylistEntity::class,
        PlaylistItemEntity::class,
        DownloadEntity::class,
        SearchHistoryEntity::class,
        VideoNoteEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class FlowDatabase : RoomDatabase() {
    abstract fun flowDao(): FlowDao

    companion object {
        const val WATCH_LATER_ID = "watch_later"

        fun create(context: Context): FlowDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                FlowDatabase::class.java,
                "flow_local.db",
            ).fallbackToDestructiveMigration().build()
    }
}
