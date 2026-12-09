package app.discair.ui.radio

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.discair.model.RadioStation
import app.discair.ui.common.ArtIcons
import app.discair.ui.common.Load
import app.discair.ui.common.LocalRepository
import app.discair.ui.common.rememberLoad
import app.discair.ui.theme.LocalPalette

internal data class RadioStationNavigation(val previous: RadioStation?, val next: RadioStation?)

internal fun adjacentStation(stations: List<RadioStation>, stationId: String?, next: Boolean): RadioStation? {
    if (stations.size < 2) return null
    val current = stations.indexOfFirst { it.id == stationId }
    if (current == -1) return null
    val step = if (next) 1 else -1
    return stations[Math.floorMod(current + step, stations.size)]
}

@Composable
internal fun rememberRadioStationNavigation(stationId: String?): RadioStationNavigation {
    val repo = LocalRepository.current
    val stationLoad = rememberLoad("radio_stations") { repo.radioStations() }
    val stations = (stationLoad.state as? Load.Ready)?.value.orEmpty()
    return RadioStationNavigation(
        previous = adjacentStation(stations, stationId, next = false),
        next = adjacentStation(stations, stationId, next = true),
    )
}

@Composable
internal fun RadioStationArtwork(
    navigation: RadioStationNavigation,
    onPlay: (RadioStation) -> Unit,
    modifier: Modifier,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit,
) {
    val (previous, next) = navigation
    val play = rememberUpdatedState(onPlay)
    val swipeModifier = if (previous != null && next != null) {
        Modifier.pointerInput(navigation) {
            var travel = 0f
            val threshold = 32.dp.toPx()
            detectHorizontalDragGestures(
                onDragStart = { travel = 0f },
                onHorizontalDrag = { _, delta -> travel += delta },
                onDragEnd = {
                    when {
                        travel <= -threshold -> play.value(next)
                        travel >= threshold -> play.value(previous)
                    }
                },
            )
        }
    } else Modifier

    Box(modifier.then(swipeModifier), contentAlignment = contentAlignment) {
        content()
        if (previous != null) {
            StationChevron(
                ArtIcons.Back, "Previous station: ${previous.name}", { onPlay(previous) },
                Modifier.align(AbsoluteAlignment.CenterLeft).padding(horizontal = 8.dp),
            )
        }
        if (next != null) {
            StationChevron(
                ArtIcons.Chevron, "Next station: ${next.name}", { onPlay(next) },
                Modifier.align(AbsoluteAlignment.CenterRight).padding(horizontal = 8.dp),
            )
        }
    }
}

@Composable
private fun StationChevron(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier) {
    val p = LocalPalette.current
    Box(
        modifier.size(48.dp).clip(CircleShape).background(p.surface.copy(alpha = 0.88f))
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = label, tint = p.text, modifier = Modifier.size(24.dp))
    }
}
