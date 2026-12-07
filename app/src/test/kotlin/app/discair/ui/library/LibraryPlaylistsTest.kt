package app.discair.ui.library

import app.discair.model.InboxEdition
import app.discair.model.LibraryPlaylistItem
import app.discair.model.PlaylistSort
import app.discair.model.PlaylistSource
import app.discair.model.SavedRadioMix
import app.discair.model.filterAndSortPlaylists
import app.discair.model.formatPlaylistDuration
import app.discair.model.toLibraryPlaylistItem
import app.discair.model.LibraryPlaylistDetail
import app.discair.model.LibrarySong
import app.discair.player.LibrarianSongSource
import app.discair.player.librarySongsToSongRefs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryPlaylistsTest {
    private val sample = listOf(
        LibraryPlaylistItem(
            id = "nd:1",
            title = "Late Night Dub",
            source = PlaylistSource.Navidrome,
            trackCount = 34,
            durationSec = 9720,
            updatedAtEpochSec = 200,
            navidromeId = "1",
        ),
        LibraryPlaylistItem(
            id = "nd:2",
            title = "Heavy Rotation",
            source = PlaylistSource.Smart,
            trackCount = 50,
            durationSec = 12840,
            updatedAtEpochSec = 300,
            navidromeId = "2",
        ),
        LibraryPlaylistItem(
            id = "mix:abc",
            title = "Boards of Canada Mix",
            source = PlaylistSource.RadioMix,
            trackCount = 25,
            ownedCount = 20,
            missingCount = 5,
            updatedAtEpochSec = 100,
            previewId = "abc",
        ),
        LibraryPlaylistItem(
            id = "inbox:7",
            title = "Tokyo Listening Bar",
            source = PlaylistSource.Inbox,
            trackCount = 18,
            ownedCount = 14,
            missingCount = 4,
            updatedAtEpochSec = 250,
            editionId = 7L,
        ),
    )

    @Test fun filtersBySourceAndQuery() {
        val radioOnly = filterAndSortPlaylists(sample, "", PlaylistSource.RadioMix, PlaylistSort.Updated, true)
        assertEquals(listOf("mix:abc"), radioOnly.map { it.id })

        val queryMatch = filterAndSortPlaylists(sample, "tokyo", PlaylistSource.All, PlaylistSort.Updated, true)
        assertEquals(listOf("inbox:7"), queryMatch.map { it.id })
    }

    @Test fun sortsByUpdatedNameTracksAndDuration() {
        assertEquals(
            listOf("nd:2", "inbox:7", "nd:1", "mix:abc"),
            filterAndSortPlaylists(sample, "", PlaylistSource.All, PlaylistSort.Updated, true).map { it.id },
        )
        assertEquals(
            listOf("mix:abc", "nd:2", "nd:1", "inbox:7"),
            filterAndSortPlaylists(sample, "", PlaylistSource.All, PlaylistSort.Name, false).map { it.id },
        )
        assertEquals(
            listOf("nd:2", "nd:1", "mix:abc", "inbox:7"),
            filterAndSortPlaylists(sample, "", PlaylistSource.All, PlaylistSort.Tracks, true).map { it.id },
        )
        assertEquals(
            listOf("nd:2", "nd:1", "inbox:7", "mix:abc"),
            filterAndSortPlaylists(sample, "", PlaylistSource.All, PlaylistSort.Duration, true).map { it.id },
        )
    }

    @Test fun formatsDurationCleanly() {
        assertEquals("", formatPlaylistDuration(0))
        assertEquals("<1m", formatPlaylistDuration(45))
        assertEquals("12m", formatPlaylistDuration(720))
        assertEquals("2h", formatPlaylistDuration(7200))
        assertEquals("2h 42m", formatPlaylistDuration(9720))
    }

    @Test fun mapsSavedRadioMixAndInboxEdition() {
        val mix = SavedRadioMix(
            previewId = "p-1",
            title = "Ambient Mix",
            pinnedAt = 1700000000.0,
            totalCount = 20,
            ownedCount = 15,
            missingCount = 5,
        ).toLibraryPlaylistItem()
        assertEquals(PlaylistSource.RadioMix, mix.source)
        assertEquals("p-1", mix.previewId)
        assertTrue(mix.canDelete)
        assertFalse(mix.canEditMetadata)

        val inbox = InboxEdition(
            id = 42L,
            title = "Weekly Finds",
            source = "listenbrainz",
            generatedAt = "2026-12-01T10:00:00Z",
            totalCount = 10,
            ownedCount = 7,
        ).toLibraryPlaylistItem()
        assertEquals(PlaylistSource.Inbox, inbox.source)
        assertEquals(42L, inbox.editionId)
        assertEquals(3, inbox.missingCount)
        assertFalse(inbox.canDelete)
    }

    @Test fun mapsLibrarianPlaylistsAndSongs() {
        val regular = LibrarianSongSource.toNavidromePlaylist(
            LibraryPlaylistDetail(
                id = "pl-1",
                name = "Favorites",
                owner = "owner",
                comment = "",
                isPublic = true,
                trackCount = 12,
                duration = 2400.0,
                changed = "2026-12-01T12:00:00Z",
                artworkUrl = "/api/owned/artwork/pl-1",
            ),
        )
        val smart = LibrarianSongSource.toNavidromePlaylist(
            LibraryPlaylistDetail(
                id = "pl-2",
                name = "Auto Smart",
                owner = "owner",
                comment = "smart playlist",
                isPublic = false,
                trackCount = 30,
                duration = 6000.0,
            ),
        )
        assertEquals("pl-1", regular.id)
        assertTrue(regular.isPublic)
        assertFalse(regular.isSmart)
        assertEquals("/api/owned/artwork/pl-1", regular.coverArt)
        assertTrue(smart.isSmart)

        val songs = librarySongsToSongRefs(
            listOf(
                LibrarySong(
                    navidromeId = "s-1",
                    title = "Track One",
                    artist = "Artist A",
                    album = "Album A",
                    albumId = "al-1",
                    duration = 200,
                ),
            ),
        )
        assertEquals(1, songs.size)
        assertEquals("s-1", songs[0].id)
        assertEquals("Track One", songs[0].title)
    }
}
