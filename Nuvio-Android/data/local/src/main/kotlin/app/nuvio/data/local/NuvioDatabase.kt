package app.nuvio.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "watchlist")
data class WatchlistEntity(
    @PrimaryKey val stableKey: String,
    val title: String,
    val contentType: String,
    val year: Int?,
    val posterUrl: String?,
    val imdbId: String?,
    val sourceAddonId: String,
    val providerItemId: String,
    val addedAtMs: Long,
)

@Entity(tableName = "playback_history")
data class PlaybackHistoryEntity(
    @PrimaryKey val historyKey: String,
    val stableKey: String,
    val title: String,
    val contentType: String,
    val season: Int?,
    val episode: Int?,
    val episodeTitle: String?,
    val posterUrl: String?,
    val positionMs: Long,
    val durationMs: Long,
    val isWatched: Boolean,
    val updatedAtMs: Long,
)

@Entity(tableName = "confirmed_provider_match")
data class ConfirmedProviderMatchEntity(
    @PrimaryKey val key: String, // "$providerId::$stableKey"
    val providerItemUrl: String,
    val confirmedAtMs: Long,
)

@Dao
interface NuvioLibraryDao {
    @Query("SELECT * FROM watchlist ORDER BY addedAtMs DESC")
    fun observeWatchlist(): Flow<List<WatchlistEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWatchlist(entity: WatchlistEntity)

    @Query("DELETE FROM watchlist WHERE stableKey = :stableKey")
    suspend fun removeWatchlist(stableKey: String)

    @Query("SELECT * FROM playback_history WHERE isWatched = 0 ORDER BY updatedAtMs DESC LIMIT 30")
    fun observeContinueWatching(): Flow<List<PlaybackHistoryEntity>>

    @Query("SELECT * FROM playback_history WHERE isWatched = 1 ORDER BY updatedAtMs DESC LIMIT 100")
    fun observeWatched(): Flow<List<PlaybackHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHistory(entity: PlaybackHistoryEntity)

    @Query("DELETE FROM playback_history WHERE historyKey = :historyKey")
    suspend fun deleteHistory(historyKey: String)

    @Query("DELETE FROM playback_history")
    suspend fun clearHistory()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConfirmedMatch(entity: ConfirmedProviderMatchEntity)

    @Query("SELECT * FROM confirmed_provider_match WHERE `key` = :key LIMIT 1")
    suspend fun findConfirmedMatch(key: String): ConfirmedProviderMatchEntity?
}

/**
 * Room database storing library, watch progress, and user-confirmed provider matches.
 * Deliberately never stores live signed stream URLs or request headers.
 */
@Database(
    entities = [
        WatchlistEntity::class,
        PlaybackHistoryEntity::class,
        ConfirmedProviderMatchEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class NuvioDatabase : RoomDatabase() {
    abstract fun libraryDao(): NuvioLibraryDao
}
