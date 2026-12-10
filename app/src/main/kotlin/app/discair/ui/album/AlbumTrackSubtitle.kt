package app.discair.ui.album

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import app.discair.model.ArtistEditionHelpers
import app.discair.model.EditionIdentity
import app.discair.model.SimilarArtist
import app.discair.model.Track

private val variousArtistNames = setOf("various artists", "various", "va", "v/a", "v.a.")

private fun String.isVariousArtists(): Boolean = trim().lowercase() in variousArtistNames

internal fun albumArtistCards(albumArtist: String, artists: List<SimilarArtist>): List<SimilarArtist> =
    if (albumArtist.isVariousArtists()) {
        artists.filter { it.name.isNotBlank() && !it.name.isVariousArtists() }
    } else {
        artists.takeIf { it.size >= 2 }.orEmpty()
    }

internal fun albumTrackSubtitle(
    albumArtist: String,
    track: Track,
    edition: EditionIdentity?,
    showWork: Boolean = false,
): String? {
    val trackArtist = if (albumArtist.isVariousArtists()) {
        track.artist?.trim()?.takeIf { it.isNotEmpty() && !it.isVariousArtists() }
    } else {
        null
    }
    val work = if (showWork || trackArtist != null) ArtistEditionHelpers.trackSubtitle(track.id, edition) else null
    return listOfNotNull(trackArtist, work).joinToString(" · ").ifEmpty { null }
}

@Composable
internal fun AlbumTrackSubtitle(subtitle: String?, color: Color) {
    if (subtitle != null) {
        Text(
            subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
