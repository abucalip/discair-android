package app.discair.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Upsert

@Entity(tableName = "library_artists", primaryKeys = ["origin", "account", "artistKey"])
data class CachedLibraryArtist(
    val origin: String,
    val account: String,
    val artistKey: String,
    val payload: String,
    val savedAt: Long,
)

@Entity(tableName = "library_albums", primaryKeys = ["origin", "account", "artistKey", "albumKey"])
data class CachedLibraryAlbum(
    val origin: String,
    val account: String,
    val artistKey: String,
    val albumKey: String,
    val payload: String,
    val savedAt: Long,
)

@Dao
abstract class LibraryCacheDao {
    @Query("SELECT * FROM library_artists WHERE origin = :origin AND account = :account AND artistKey = :key")
    abstract suspend fun artist(origin: String, account: String, key: String): CachedLibraryArtist?

    @Query("""
        SELECT * FROM library_albums
        WHERE origin = :origin AND account = :account AND artistKey = :artistKey AND albumKey = :albumKey
    """)
    abstract suspend fun album(origin: String, account: String, artistKey: String, albumKey: String): CachedLibraryAlbum?

    @Upsert
    abstract suspend fun save(artist: CachedLibraryArtist)

    @Upsert
    abstract suspend fun save(album: CachedLibraryAlbum)

    @Query("DELETE FROM library_artists WHERE origin = :origin AND account = :account")
    protected abstract suspend fun deleteArtists(origin: String, account: String)

    @Query("DELETE FROM library_albums WHERE origin = :origin AND account = :account")
    protected abstract suspend fun deleteAlbums(origin: String, account: String)

    @Transaction
    open suspend fun clear(origin: String, account: String) {
        deleteArtists(origin, account)
        deleteAlbums(origin, account)
    }
}

/** Version 1 is a new store. Existing file-backed responses remain available to existing callers. */
@Database(entities = [CachedLibraryArtist::class, CachedLibraryAlbum::class], version = 1)
abstract class LibraryCacheDatabase : RoomDatabase() {
    abstract fun library(): LibraryCacheDao

    companion object {
        fun open(context: Context): LibraryCacheDatabase =
            Room.databaseBuilder(context.applicationContext, LibraryCacheDatabase::class.java, "library-cache.db")
                .build()
    }
}
