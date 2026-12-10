package app.discair.ui.album

import app.discair.model.AlbumPage
import app.discair.model.ApiJson
import app.discair.model.EditionIdentity
import app.discair.model.MusicWork
import app.discair.model.RecordingIdentity
import app.discair.model.Track
import app.discair.player.albumTracksToSongRefs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VariousArtistsAlbumTest {
    @Test
    fun displaysIndividualCreditsForEveryCompilationAlias() {
        val track = Track(artist = "  Nina Simone  ")
        for (alias in listOf("Various Artists", "vArIoUs", "Va", " V/a ", "v.A.")) {
            assertEquals("Nina Simone", albumTrackSubtitle(alias, track, null))
        }
        assertNull(albumTrackSubtitle("Nina Simone", track, null))
        for (artist in listOf(null, " ", "VARIOUS ARTISTS", "Various", "va", "V/A", "V.A.")) {
            assertNull(albumTrackSubtitle("Various Artists", track.copy(artist = artist), null))
        }
    }

    @Test
    fun combinesTrackArtistAndWorkAndPreservesExistingWorkSubtitle() {
        val track = Track(id = "song-1", artist = "Nina Simone")
        val edition = EditionIdentity(recordings = mapOf(
            "song-1" to RecordingIdentity(works = listOf(MusicWork(mbid = "work-1", title = "Sinnerman"))),
        ))
        assertEquals("Nina Simone · Work: Sinnerman", albumTrackSubtitle("VA", track, edition))
        assertEquals("Work: Sinnerman", albumTrackSubtitle("Nina Simone", track, edition, showWork = true))
        assertEquals("Work: Sinnerman", albumTrackSubtitle("VA", track.copy(artist = "VA"), edition, showWork = true))
    }

    @Test
    fun decodesTrackAndAlbumArtistCreditsAndUsesTrackArtistForPlayback() {
        val page = ApiJson.decodeFromString(AlbumPage.serializer(), """
            {
              "sections": {
                "album": {"available": true, "album": {"artist": "Various Artists"}},
                "tracks": {"available": true, "items": [
                  {"title": "Sinnerman", "artist": "Nina Simone", "navidrome_id": "song-1", "track_number": 1},
                  {"title": "Uncredited", "navidrome_id": "song-2", "track_number": 2},
                  {"title": "Unknown credit", "artist": null}
                ]},
                "album_artists": {"available": true, "items": [
                  {"name": "Various Artists"}, {"name": " "},
                  {"name": "Nina Simone", "key": "nina-simone", "id": "artist-1", "artwork_url": "/cover"},
                  {"name": "Billie Holiday", "key": "billie-holiday"}
                ]}
              }
            }
        """.trimIndent())
        val sections = page.sections
        val artist = sections.album.album!!.artist
        assertEquals(listOf("Nina Simone", null, null), sections.tracks.items.map { it.artist })
        val songs = albumTracksToSongRefs(sections.tracks.items, "album-1", "Compilation", artist)
        assertEquals(listOf("Nina Simone", "Various Artists"), songs.map { it.artist })

        val artists = sections.albumArtists.items
        val cards = albumArtistCards(artist, artists)
        assertEquals(artists.drop(2), cards)
        assertEquals(listOf(cards.first()), albumArtistCards("V/A", artists.take(3)))
        assertTrue(albumArtistCards(artist, artists.take(2)).isEmpty())
    }
}
