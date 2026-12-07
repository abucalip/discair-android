package app.discair.player

import app.discair.model.AlbumInfo
import app.discair.model.AlbumPage
import app.discair.model.AlbumSection
import app.discair.model.AlbumSections
import app.discair.model.OwnedAlbum
import app.discair.model.ArtistPage
import app.discair.model.ArtistSections
import app.discair.model.CreateLibraryPlaylist
import app.discair.model.GenreTiles
import app.discair.model.LibraryAlbum
import app.discair.model.LibraryArtist
import app.discair.model.LibraryPlaylistDetail
import app.discair.model.LibraryPlaylists
import app.discair.model.LibrarySong
import app.discair.model.Page
import app.discair.model.Section
import app.discair.model.Track
import app.discair.model.UpdateLibraryPlaylist
import app.discair.net.ConnectionException
import app.discair.net.ConnectionFailure
import app.discair.net.LibrarianLibraryApi
import java.io.IOException
import okhttp3.ResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Call
import retrofit2.Response

class SongSourceTest {
    private open class StubApi : LibrarianLibraryApi {
        override suspend fun artists(query: String?, sort: String?, order: String?, cursor: String?, limit: Int?): Page<LibraryArtist> =
            throw UnsupportedOperationException()
        override suspend fun albums(query: String?, sort: String?, order: String?, cursor: String?, limit: Int?, filter: String?): Page<LibraryAlbum> =
            throw UnsupportedOperationException()
        override suspend fun songs(query: String?, sort: String?, order: String?, cursor: String?, limit: Int?): Page<LibrarySong> =
            throw UnsupportedOperationException()
        override suspend fun genres(): GenreTiles = throw UnsupportedOperationException()
        override fun search(query: String, types: String?, scope: String?, limit: Int?): Call<ResponseBody> =
            throw UnsupportedOperationException()
        override suspend fun artist(key: String, id: String?, enrich: Boolean, name: String?, mbid: String?, language: String?): ArtistPage =
            ArtistPage()
        override suspend fun album(artistKey: String, albumKey: String, id: String?, enrich: Boolean, artist: String?, name: String?, year: Int?, mbid: String?): AlbumPage =
            AlbumPage()
        override suspend fun artwork(id: String, size: Int?, etag: String?): Response<ResponseBody> =
            throw UnsupportedOperationException()
        override suspend fun playlists(): LibraryPlaylists = LibraryPlaylists(emptyList())
        override suspend fun playlist(id: String): LibraryPlaylistDetail = throw UnsupportedOperationException()
        override suspend fun createPlaylist(body: CreateLibraryPlaylist): LibraryPlaylistDetail = throw UnsupportedOperationException()
        override suspend fun updatePlaylist(id: String, body: UpdateLibraryPlaylist): LibraryPlaylistDetail = throw UnsupportedOperationException()
        override suspend fun deletePlaylist(id: String): Response<Unit> = Response.success(Unit)
    }

    @Test fun playlistsAndPlaylistSongsReadFromLibrarianApi() {
        val api = object : StubApi() {
            override suspend fun playlists() = LibraryPlaylists(
                items = listOf(
                    LibraryPlaylistDetail(
                        id = "pl-1", name = "Favorites", owner = "owner", comment = "",
                        isPublic = true, trackCount = 2, duration = 410.0,
                        changed = "2026-12-01T12:00:00Z", artworkUrl = "/api/owned/artwork/pl-1",
                    ),
                    LibraryPlaylistDetail(
                        id = "pl-2", name = "Smart Mix", owner = "owner", comment = "smart playlist",
                        isPublic = false, trackCount = 10, duration = 2000.0,
                    ),
                ),
            )

            override suspend fun playlist(id: String) = LibraryPlaylistDetail(
                id = id, name = "Favorites", owner = "owner", comment = "",
                isPublic = true, trackCount = 2, duration = 410.0,
                tracks = listOf(
                    LibrarySong(
                        navidromeId = "s-1", title = "Track One", artist = "Artist A",
                        album = "Album A", albumId = "al-1", duration = 200,
                        trackNumber = 1, discNumber = 1, bitRate = 320, suffix = "flac",
                    ),
                    LibrarySong(
                        navidromeId = "bad/id", title = "Invalid", artist = "Artist A",
                        album = "Album A", albumId = "al-1", duration = 100,
                    ),
                ),
            )
        }
        val source = LibrarianSongSource(api)
        val lists = source.playlists()
        assertEquals(2, lists.size)
        assertEquals("pl-1", lists[0].id)
        assertTrue(lists[0].isPublic)
        assertFalse(lists[0].isSmart)
        assertEquals("/api/owned/artwork/pl-1", lists[0].coverArt)
        assertTrue(lists[1].isSmart)

        val songs = source.playlistSongs("pl-1")
        assertEquals(1, songs.size)
        assertEquals("s-1", songs[0].id)
        assertEquals("Track One", songs[0].title)
        assertEquals("al-1", songs[0].albumId)
        assertEquals(320, songs[0].bitRateKbps)
    }

    @Test fun playlistCrudDelegatesToLibrarianApi() {
        var created: CreateLibraryPlaylist? = null
        var updated: Pair<String, UpdateLibraryPlaylist>? = null
        var deleted: String? = null
        val api = object : StubApi() {
            override suspend fun createPlaylist(body: CreateLibraryPlaylist): LibraryPlaylistDetail {
                created = body
                return LibraryPlaylistDetail(
                    id = "pl-new", name = body.name, owner = "owner", comment = "",
                    isPublic = false, trackCount = body.trackIds.size, duration = 0.0,
                )
            }

            override suspend fun updatePlaylist(id: String, body: UpdateLibraryPlaylist): LibraryPlaylistDetail {
                updated = id to body
                return LibraryPlaylistDetail(
                    id = id, name = body.name.orEmpty(), owner = "owner", comment = "",
                    isPublic = false, trackCount = 0, duration = 0.0,
                )
            }

            override suspend fun deletePlaylist(id: String): Response<Unit> {
                deleted = id
                return Response.success(Unit)
            }
        }
        val source = LibrarianSongSource(api)
        val result = source.createPlaylist("Road Trip", listOf("s-1", "bad/id", "s-2"))
        assertEquals("pl-new", result.id)
        assertEquals(listOf("s-1", "s-2"), created?.trackIds)

        source.updatePlaylist("pl-new", name = "Long Road Trip")
        assertEquals("pl-new", updated?.first)
        assertEquals("Long Road Trip", updated?.second?.name)

        source.deletePlaylist("pl-new")
        assertEquals("pl-new", deleted)
    }

    @Test fun albumSongsAndArtistAlbumIdsUseLocalFirstLibrarianEndpoints() {
        var albumEnrich: Boolean? = null
        var artistEnrich: Boolean? = null
        val api = object : StubApi() {
            override suspend fun album(
                artistKey: String, albumKey: String, id: String?, enrich: Boolean,
                artist: String?, name: String?, year: Int?, mbid: String?,
            ): AlbumPage {
                albumEnrich = enrich
                return AlbumPage(
                    sections = AlbumSections(
                        album = AlbumSection(album = AlbumInfo(id = "al1", name = "Al", artist = "Ar", year = 2020)),
                        tracks = Section(
                            items = listOf(
                                Track(navidromeId = "c", title = "C", number = 1, disc = 2, duration = 100),
                                Track(navidromeId = "b", title = "B", number = 2, disc = 1, duration = 100),
                                Track(navidromeId = "a", title = "A", number = 1, disc = 1, duration = 100),
                            ),
                        ),
                    ),
                )
            }

            override suspend fun artist(
                key: String, id: String?, enrich: Boolean, name: String?, mbid: String?, language: String?,
            ): ArtistPage {
                artistEnrich = enrich
                return ArtistPage(
                    sections = ArtistSections(
                        ownedAlbums = Section(
                            items = listOf(
                                OwnedAlbum(id = "al1", name = "One"),
                                OwnedAlbum(id = "bad/id", name = "Bad"),
                                OwnedAlbum(id = "al2", name = "Two"),
                            ),
                        ),
                    ),
                )
            }
        }
        val source = LibrarianSongSource(api)
        val songs = source.albumSongs("al1")
        assertEquals(false, albumEnrich)
        assertEquals(listOf("a", "b", "c"), songs.map { it.id })
        assertEquals("Ar", songs[0].artist)
        assertEquals("Al", songs[0].album)

        val albums = source.artistAlbumIds("ar1")
        assertEquals(false, artistEnrich)
        assertEquals(listOf("al1", "al2"), albums)
    }

    @Test fun badIdsNeverCallApi() {
        var called = false
        val api = object : StubApi() {
            override suspend fun playlist(id: String): LibraryPlaylistDetail {
                called = true
                return super.playlist(id)
            }
            override suspend fun album(artistKey: String, albumKey: String, id: String?, enrich: Boolean, artist: String?, name: String?, year: Int?, mbid: String?): AlbumPage {
                called = true
                return super.album(artistKey, albumKey, id, enrich, artist, name, year, mbid)
            }
        }
        val source = LibrarianSongSource(api)
        for (id in listOf("", "a/b", "a&x=1", "..")) {
            assertThrows(SongSourceException::class.java) { source.albumSongs(id) }
            assertThrows(SongSourceException::class.java) { source.playlistSongs(id) }
        }
        assertFalse(called)
    }

    @Test fun failuresAreClassified() {
        fun failing(error: Throwable) = LibrarianSongSource(object : StubApi() {
            override suspend fun playlists(): LibraryPlaylists = throw error
        })
        assertEquals(SongSourceProblem.Unauthorised, assertThrows(SongSourceException::class.java) {
            failing(ConnectionException(ConnectionFailure.Unauthorised())).playlists()
        }.problem)
        assertEquals(SongSourceProblem.NotFound, assertThrows(SongSourceException::class.java) {
            failing(ConnectionException(ConnectionFailure.Server(404, "missing"))).playlists()
        }.problem)
        assertEquals(SongSourceProblem.Unreachable, assertThrows(SongSourceException::class.java) {
            failing(IOException("offline")).playlists()
        }.problem)
    }

    @Test fun matchingPrefersTheTitleThenTheTrackNumber() {
        val songs = listOf(SongRef("a", "Intro", "x", "y", "al", 1, null, 10), SongRef("b", "Don't Stop", "x", "y", "al", 2, null, 10))
        assertEquals("b", matchSong(songs, "dont stop", 9)?.id)
        assertEquals("a", matchSong(songs, "Remastered Intro", 1)?.id)
        assertNull(matchSong(songs, "Nothing", 7))
        assertNull(matchSong(songs, "", null))
    }

    @Test fun matchingReadsNumbersAndSharedTitlesOnTheRightDisc() {
        val songs = listOf(
            SongRef("d1", "Intro", "x", "y", "al", 1, 1, 10), SongRef("d1b", "One", "x", "y", "al", 2, 1, 10),
            SongRef("d2", "Intro", "x", "y", "al", 1, 2, 10), SongRef("d2b", "Two", "x", "y", "al", 2, 2, 10),
        )
        assertEquals("d2", matchSong(songs, "Intro", 1, 2)?.id)
        assertEquals("d1", matchSong(songs, "Intro", 1, 1)?.id)
        assertEquals("d2b", matchSong(songs, "Renamed", 2, 2)?.id)
    }
}
