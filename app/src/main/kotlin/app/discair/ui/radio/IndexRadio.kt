package app.discair.ui.radio

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import app.discair.player.SLEEP_TIMER_MINUTES
import app.discair.player.sleepTimerText
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.discair.model.RadioDownload
import app.discair.model.RadioNow
import app.discair.model.RadioNowState
import app.discair.model.RadioPlay
import app.discair.model.RadioStation
import app.discair.model.radioLogoRequest
import app.discair.model.radioNowText
import app.discair.player.PlayerController
import app.discair.player.PlayerUiState
import app.discair.player.QueueItem
import app.discair.player.RadioLive
import app.discair.player.RadioPlayback
import app.discair.player.SleepTimer
import app.discair.ui.LocalBottomClearance
import app.discair.ui.common.AlbumCover
import app.discair.ui.common.Cover
import app.discair.ui.common.IndexButton
import app.discair.ui.common.IndexButtonKind
import app.discair.ui.common.IndexGet
import app.discair.ui.common.IndexGetButton
import app.discair.ui.common.IndexIcons
import app.discair.ui.common.IndexLabel
import app.discair.ui.common.IndexMuted
import app.discair.ui.common.IndexPageBar
import app.discair.ui.common.IndexPageHead
import app.discair.ui.common.IndexPlayingBars
import app.discair.ui.common.IndexRow
import app.discair.ui.common.IndexRules
import app.discair.ui.common.IndexState
import app.discair.ui.common.IndexTabs
import app.discair.ui.common.IndexTag
import app.discair.ui.common.IndexType
import app.discair.ui.common.Load
import app.discair.ui.common.LocalRepository
import app.discair.ui.common.indexArrive
import app.discair.ui.common.rememberLoad
import app.discair.ui.home.GalleryHomeRules
import app.discair.ui.home.Inline
import app.discair.ui.player.IndexPlayerBar
import app.discair.ui.theme.LocalPalette
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/*
 * Index's (Layout.Index) Radio pages. Spec: docs/plans/INDEX_THEME.md step I5; mockup: docs/design/index/pages/radio, frames 1 to 3. RadioScreen, HeardScreen and
 * RadioNowPlayingSheet reach this behind isIndex(); the data, polling, favourites, playing and Get are theirs, unchanged. Radio's Stations and Heard are two tabs
 * of one page, as the mockup draws them; the Heard route (from Home and from the live page) shows the same Heard list on its own.
 */

/** The pure words of Index's Radio pages (unit-tested). */
object IndexRadioRules {
    const val TAB_STATIONS = 0
    const val TAB_HEARD = 1
    val tabs: List<String> = listOf("Stations", "Heard")

    /** The live page's plate initials size (Inter Tight 120); the plate itself is square. */
    const val PLATE_INITIALS_SP = 120

    fun adjacentStation(stations: List<RadioStation>, stationId: String?, next: Boolean): RadioStation? {
        if (stations.size < 2) return null
        val current = stations.indexOfFirst { it.id == stationId }
        if (current == -1) return null
        val step = if (next) 1 else -1
        return stations[Math.floorMod(current + step, stations.size)]
    }

    /** "01": a row's number. */
    fun number(index: Int): String = "%02d".format(index + 1)

    /** When a station was last heard: the station's own last play, or the newest song heard on it (by name), whichever is later; null when neither is known. */
    fun lastHeardAt(station: RadioStation, plays: List<RadioPlay>): Double? =
        (plays.filter { it.stationName == station.name }.mapNotNull { it.heardAt } + listOfNotNull(station.lastPlayedAt)).maxOrNull()

    /**
     * A station row's meta line. The station on air says what is playing (or why nothing is said); another says "Last heard · Today" when that is known, and
     * otherwise the same honest live words every theme shows.
     */
    fun stationMeta(onAir: Boolean, lastHeard: String, live: String): String = when {
        onAir -> live
        lastHeard.isNotEmpty() -> "Last heard · $lastHeard"
        else -> live
    }

    /** When a song was heard, for a Heard row: "08:12" today, "Yesterday 22:40", else "12 Nov 22:40"; null when no time is known. [heardAt] is epoch seconds. */
    fun heardWhen(heardAt: Double?, now: Instant, zone: ZoneId = ZoneId.systemDefault()): String? {
        if (heardAt == null) return null
        val time = Instant.ofEpochMilli((heardAt * 1000).toLong()).atZone(zone)
        val clock = DateTimeFormatter.ofPattern("HH:mm").format(time)
        val ago = java.time.temporal.ChronoUnit.DAYS.between(time.toLocalDate(), now.atZone(zone).toLocalDate())
        return when {
            ago <= 0 -> clock
            ago == 1L -> "Yesterday $clock"
            else -> DateTimeFormatter.ofPattern("d MMM", java.util.Locale.ENGLISH).format(time) + " $clock"
        }
    }

    /** A Heard row's meta line: "Massive Attack · FIP · 08:12". A song with no artist leaves the artist out; its row says "No artist" at the end instead. */
    fun heardMeta(play: RadioPlay, time: String?): String =
        listOfNotNull(play.artist?.takeIf { it.isNotBlank() }, play.stationName.takeIf { it.isNotBlank() }, time).joinToString(" · ")

    /** The live page's line over the song: "FIP Groove · now", or "FIP Groove · paused" while it is not playing. */
    fun airLine(station: String, playing: Boolean): String =
        listOfNotNull(station.trim().takeIf { it.isNotEmpty() }, if (playing) "now" else "paused").joinToString(" · ")

    /** The word under the sleep cell: "Sleep" when off, else the minutes left ("37 min"), rounded up like [app.discair.player.sleepTimerText]. */
    fun sleepWord(remainingMs: Long?): String =
        if (remainingMs == null) "Sleep" else "${((remainingMs + 59_999) / 60_000).toInt().coerceAtLeast(1)} min"

    fun downloadDescription(download: RadioDownload): String = when (download) {
        RadioDownload.Waiting -> "Download this track after about 30 seconds"
        RadioDownload.Ready -> "Download this track"
        RadioDownload.Working -> "Downloading this track"
        RadioDownload.Done -> "Track requested. See Downloads"
        RadioDownload.Owned -> "Track already in your library"
        RadioDownload.Failed -> "Retry downloading this track"
    }
}

/** A station's logo on its initials tile (`raised`, Inter Tight): the tile shows while the logo loads and when there is none. */
@Composable
private fun StationTile(name: String, logo: String?, side: androidx.compose.ui.unit.Dp, initialsSp: Int, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Box(modifier.size(side).background(p.raised), contentAlignment = Alignment.Center) {
        Text(GalleryHomeRules.initials(name), color = p.text, style = IndexType.section().copy(fontSize = initialsSp.sp, lineHeight = initialsSp.sp), maxLines = 1)
        Cover(logo, Modifier.size(side), rect = true)
    }
}

// ----- 1 and 3. the Radio page: Stations and Heard -----------------------------------------------------------------

/**
 * The Radio page: the page bar, "Radio" with the station count, the STATIONS · HEARD tabs, then the chosen list. Stations: numbered rows with the logo tile
 * and when each was last heard; the station on air shows the playing bars, the others a play glyph. A tap plays (or opens the live page of the one on air); a
 * long press, or the screen reader's action, adds or removes the favourite. Heard: the songs heard on the radio, with Get, a state word or "No artist".
 */
@Composable
internal fun IndexRadioPage(
    onBack: () -> Unit, stations: Load<List<RadioStation>>, reload: () -> Unit, message: String?,
    favourite: (RadioStation) -> Boolean, now: (RadioStation) -> RadioNow?, onAirId: String?, playing: Boolean,
    onPlay: (RadioStation) -> Unit, onFavourite: (RadioStation) -> Unit,
) {
    val repo = LocalRepository.current
    val radio = LocalRadio.current
    val live by radio.state.collectAsState()
    val plays = rememberLoad("radio_plays") { repo.radioPlays() }
    var tab by rememberSaveable { mutableIntStateOf(IndexRadioRules.TAB_STATIONS) }
    val p = LocalPalette.current
    val heardPlays = (plays.state as? Load.Ready)?.value.orEmpty()
    val clock = remember { Instant.now() }
    Column(Modifier.fillMaxSize()) {
        IndexPageBar("Radio", onBack)
        LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(bottom = 24.dp + LocalBottomClearance.current)) {
            item(key = "head") {
                val count = (stations as? Load.Ready)?.value?.size?.takeIf { it > 0 }
                IndexPageHead("Radio", count = if (tab == IndexRadioRules.TAB_STATIONS) count?.toString() else null)
                IndexTabs(IndexRadioRules.tabs, tab, { tab = it }, Modifier.padding(top = 12.dp))
            }
            if (tab == IndexRadioRules.TAB_HEARD) {
                indexHeardItems(plays.state, plays.reload, live, clock) { radio.download(it) }
                return@LazyColumn
            }
            message?.let { text ->
                item(key = "message") {
                    Text(text, Modifier.padding(horizontal = IndexRules.GUTTER.dp, vertical = 8.dp).semantics { liveRegion = LiveRegionMode.Polite }, color = p.chartRedText, style = IndexType.body())
                }
            }
            when (stations) {
                Load.Loading -> item { IndexMuted("Loading…", Modifier.padding(IndexRules.GUTTER.dp)) }
                is Load.Failed -> item { Inline(stations.failure.message, reload) }
                is Load.Ready -> {
                    if (stations.value.isEmpty()) item { IndexMuted("No radio stations. Add them in Navidrome and they appear here.", Modifier.padding(IndexRules.GUTTER.dp)) }
                    itemsIndexed(stations.value, key = { _, s -> s.id }) { i, station ->
                        StationRow(
                            i, station, favourite(station), onAirId == station.id, playing,
                            IndexRadioRules.stationMeta(onAirId == station.id, GalleryHomeRules.lastHeard(IndexRadioRules.lastHeardAt(station, heardPlays), clock), stripText(station, now(station))),
                            { onPlay(station) }, { onFavourite(station) }, Modifier.animateItem().indexArrive(i + 1, tab),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StationRow(
    index: Int, station: RadioStation, favourite: Boolean, onAir: Boolean, playing: Boolean, meta: String, onPlay: () -> Unit, onFavourite: () -> Unit, modifier: Modifier,
) {
    val repo = LocalRepository.current
    var menu by remember { mutableStateOf(false) }
    val favouriteLabel = if (favourite) "Remove ${station.name} from favourites" else "Add ${station.name} to favourites"
    Box(
        modifier.padding(horizontal = IndexRules.GUTTER.dp)
            .combinedClickable(onClickLabel = "Play ${station.name}", role = Role.Button, onLongClickLabel = "Favourite", onLongClick = { menu = true }, onClick = onPlay)
            .semantics {
                if (onAir) stateDescription = "On air"
                customActions = listOf(CustomAccessibilityAction(favouriteLabel) { onFavourite(); true })
            },
    ) {
        IndexRow(
            station.name, meta = meta, number = IndexRadioRules.number(index),
            lead = { StationTile(station.name, radioLogoRequest(repo.absolute(station.logoUrl), 128), 48.dp, 16) },
            trail = {
                // The station on air shows the moving bars; the others a play glyph (the row itself plays). A favourite is said in words, never a mark alone.
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (favourite) IndexState("Favourite")
                    if (onAir) IndexPlayingBars(playing, Modifier.padding(end = 4.dp))
                    else Icon(IndexIcons.Play, null, tint = LocalPalette.current.text, modifier = Modifier.size(IndexRules.ICON_INLINE.dp))
                }
            },
        )
        if (menu) app.discair.ui.common.IndexMenuSheet(
            listOf(app.discair.ui.common.IndexMenuItem(if (favourite) "Remove from favourites" else "Add to favourites", icon = IndexIcons.Heart) { onFavourite() }),
            onDismiss = { menu = false },
            header = app.discair.ui.common.IndexMenuHeader(station.name, "Station") { StationTile(station.name, radioLogoRequest(repo.absolute(station.logoUrl), 128), app.discair.ui.common.IndexSheetRules.HEADER_ART.dp, 16) },
        )
    }
}

/** The Heard list's items: the message, the loading and empty words, then one numbered row per song heard. Shared by the Radio page's tab and the Heard route. */
private fun LazyListScope.indexHeardItems(plays: Load<List<RadioPlay>>, reload: () -> Unit, live: RadioLive, now: Instant, onDownload: (Long) -> Unit) {
    live.message?.let { text ->
        item(key = "heard-message") { IndexMuted(text, Modifier.padding(horizontal = IndexRules.GUTTER.dp, vertical = 8.dp).semantics { liveRegion = LiveRegionMode.Polite }) }
    }
    when (plays) {
        Load.Loading -> item { IndexMuted("Loading…", Modifier.padding(IndexRules.GUTTER.dp)) }
        is Load.Failed -> item { Inline(plays.failure.message, reload) }
        is Load.Ready -> {
            if (plays.value.isEmpty()) item { IndexMuted("Nothing heard yet. A track is logged once you have listened to it for about 30 seconds.", Modifier.padding(IndexRules.GUTTER.dp)) }
            itemsIndexed(plays.value, key = { _, play -> "heard-${play.id}" }) { i, play ->
                HeardRow(i, play, live.downloadFor(play.id, play.grabbed, play.inLibrary), live.failed[play.id], now, { onDownload(play.id) }, Modifier.animateItem().indexArrive(i + 1, "heard"))
            }
        }
    }
}

@Composable
private fun HeardRow(index: Int, play: RadioPlay, download: RadioDownload, failure: String?, now: Instant, onDownload: () -> Unit, modifier: Modifier) {
    val p = LocalPalette.current
    val trailing = CoverStackRadioRules.trailing(play.hasArtist, download)
    val meta = IndexRadioRules.heardMeta(play, IndexRadioRules.heardWhen(play.heardAt, now)) + (failure?.let { " · $it" } ?: "")
    val album = play.album?.takeIf { it.isNotBlank() }
    val artist = play.artist?.takeIf { it.isNotBlank() }
    IndexRow(
        play.title, modifier.padding(horizontal = IndexRules.GUTTER.dp), meta = meta, number = IndexRadioRules.number(index),
        lead = {
            if (artist != null && album != null) AlbumCover(artist, album, null, Modifier.size(48.dp), rect = true)
            else Box(Modifier.size(48.dp).background(p.raised), contentAlignment = Alignment.Center) { Icon(IndexIcons.MusicNote, null, tint = p.text, modifier = Modifier.size(IndexRules.ICON.dp)) }
        },
        trail = {
            when (trailing) {
                CoverStackRadioRules.Trailing.Get -> IndexGetButton(IndexGet.Idle, onDownload, Modifier.semantics { contentDescription = "Get ${play.title}" })
                CoverStackRadioRules.Trailing.TryAgain -> IndexButton("Try again", onDownload, Modifier.semantics { contentDescription = "Try again: ${play.title}" }, kind = IndexButtonKind.Ghost, small = true)
                CoverStackRadioRules.Trailing.InLibrary -> IndexState("In library", color = p.ok)
                CoverStackRadioRules.Trailing.Requested -> IndexState("Requested")
                CoverStackRadioRules.Trailing.Working -> IndexGetButton(IndexGet.Pending, {})
                CoverStackRadioRules.Trailing.None -> IndexState("No artist")
            }
        },
    )
}

/** The Heard route on Index: the page bar and "Heard" over the same list as the Radio page's Heard tab. */
@Composable
internal fun IndexHeard(onBack: () -> Unit, plays: Load<List<RadioPlay>>, reload: () -> Unit, live: RadioLive, onDownload: (Long) -> Unit) {
    val clock = remember { Instant.now() }
    Column(Modifier.fillMaxSize()) {
        IndexPageBar("Heard on radio", onBack)
        LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(bottom = 24.dp + LocalBottomClearance.current)) {
            item(key = "head") { IndexPageHead("Heard") }
            indexHeardItems(plays, reload, live, clock, onDownload)
        }
    }
}

// ----- 2. live radio ----------------------------------------------------------------------------------------------

/**
 * The live page on the `surface` page, risen like Now Playing (IndexPlayerFrame), cover first: the bar, a square plate filled by the song's cover (or the
 * station logo, initials under it) with the ON AIR tag and the logo badge, "FIP Groove · now", the song and artist, a row with Sleep, Play/Pause and
 * Heard, then the centered cloud download button.
 */
@Composable
internal fun IndexRadioNow(
    state: PlayerUiState, controller: PlayerController, radio: RadioPlayback, sleep: SleepTimer, live: RadioLive, item: QueueItem,
    artwork: String?, status: String?, onDismiss: () -> Unit, onOpenHeard: () -> Unit,
    onOpenArtist: (String) -> Unit = {}, onOpenAlbum: (String, String) -> Unit = { _, _ -> },
) {
    val p = LocalPalette.current
    val repo = LocalRepository.current
    val stationLoad = rememberLoad("radio_stations") { repo.radioStations() }
    val stations = (stationLoad.state as? Load.Ready)?.value.orEmpty()
    val previous = IndexRadioRules.adjacentStation(stations, live.stationId, next = false)
    val next = IndexRadioRules.adjacentStation(stations, live.stationId, next = true)
    val (headline, under) = CoverStackRadioRules.headline(item.title, live.now, item.artist)
    Column(Modifier.fillMaxSize().background(p.surface).navigationBarsPadding()) {
        IndexPlayerBar("Live radio", "Close now playing", onDismiss, listOf("Heard on radio" to onOpenHeard))
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
            // Cover first: a square plate filled edge to edge by the song's cover (or the logo), with the station logo badge once a song cover shows.
            Box(
                Modifier.padding(start = IndexRules.GUTTER.dp, end = IndexRules.GUTTER.dp, top = 6.dp).fillMaxWidth().widthIn(max = 480.dp).aspectRatio(1f).background(p.raised)
                    .then(
                        if (previous != null && next != null) Modifier.pointerInput(previous, next, radio) {
                            var travel = 0f
                            val threshold = 32.dp.toPx()
                            detectHorizontalDragGestures(
                                onDragStart = { travel = 0f },
                                onHorizontalDrag = { _, delta -> travel += delta },
                                onDragEnd = {
                                    when {
                                        travel <= -threshold -> radio.play(next)
                                        travel >= threshold -> radio.play(previous)
                                    }
                                },
                            )
                        } else Modifier,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(GalleryHomeRules.initials(item.title), color = p.text, style = IndexType.display().copy(fontSize = IndexRadioRules.PLATE_INITIALS_SP.sp, lineHeight = IndexRadioRules.PLATE_INITIALS_SP.sp), maxLines = 1)
                if (artwork != null) Cover(artwork, Modifier.fillMaxSize(), rect = true)
                IndexTag(CoverStackRadioRules.airTag(state.isPlaying), Modifier.align(Alignment.TopStart).padding(12.dp), accent = state.isPlaying)
                RadioArtworkBadges(live, item, onOpenArtist, onOpenAlbum, Modifier.align(Alignment.BottomEnd), badgeSize = 48.dp)
                if (previous != null) {
                    StationChevron(
                        IndexIcons.Back, "Previous station: ${previous.name}", { radio.play(previous) },
                        Modifier.align(AbsoluteAlignment.CenterLeft).padding(horizontal = 8.dp),
                    )
                }
                if (next != null) {
                    StationChevron(
                        IndexIcons.Chevron, "Next station: ${next.name}", { radio.play(next) },
                        Modifier.align(AbsoluteAlignment.CenterRight).padding(horizontal = 8.dp),
                    )
                }
            }
            Column(Modifier.fillMaxWidth().padding(start = IndexRules.GUTTER.dp, end = IndexRules.GUTTER.dp, top = 16.dp)) {
                IndexLabel(IndexRadioRules.airLine(item.title, state.isPlaying), color = p.accent)
                Text(
                    headline, style = IndexType.display().copy(fontSize = 36.sp, lineHeight = 33.sp), color = p.text, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 6.dp, bottom = 2.dp).semantics { heading() },
                )
                val by = GalleryRadioRules.byLine(live.now, under)
                if (by.isNotBlank()) Text(by, style = IndexType.body(), color = p.textMuted, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                live.now?.let { LiveNote(it, live.proxied) }
                // Trouble with the stream, in words, with the ways out (unchanged).
                if (status != null) Text(status, style = IndexType.body(), color = p.text, modifier = Modifier.padding(top = 8.dp).semantics { liveRegion = LiveRegionMode.Polite })
                if (state.signInRequired) IndexButton("Sign in again", { controller.dismissSignIn(); onDismiss() }, kind = IndexButtonKind.Ghost, small = true)
                if (state.waitingForNetwork || live.unreachable) IndexButton("Retry now", radio::retry, kind = IndexButtonKind.Ghost, small = true)
            }
            val left by sleep.remainingMs.collectAsState()
            var sleepOpen by remember { mutableStateOf(false) }
            Row(Modifier.fillMaxWidth().padding(start = IndexRules.GUTTER.dp, end = IndexRules.GUTTER.dp, top = 22.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    LabelledCell(IndexIcons.Moon, IndexRadioRules.sleepWord(left), "${sleepTimerText(left)}. Change", { sleepOpen = true }, tint = if (left != null) p.accent else p.text)
                    androidx.compose.material3.DropdownMenu(expanded = sleepOpen, onDismissRequest = { sleepOpen = false }) {
                        SLEEP_TIMER_MINUTES.forEach { minutes ->
                            androidx.compose.material3.DropdownMenuItem(text = { Text("$minutes minutes") }, onClick = { sleep.start(minutes); sleepOpen = false }, modifier = Modifier.heightIn(min = IndexRules.TOUCH_MIN.dp))
                        }
                        if (left != null) androidx.compose.material3.DropdownMenuItem(text = { Text("Turn off") }, onClick = { sleep.cancel(); sleepOpen = false }, modifier = Modifier.heightIn(min = IndexRules.TOUCH_MIN.dp))
                    }
                }
                Box(Modifier.weight(1.4f), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.size(72.dp).clip(RoundedCornerShape(IndexRules.BUTTON_RADIUS.dp)).background(p.control)
                            .clickable(role = Role.Button, onClick = controller::playPause).semantics { contentDescription = if (state.isPlaying) "Pause" else "Play" },
                        contentAlignment = Alignment.Center,
                    ) { Icon(if (state.isPlaying) IndexIcons.Pause else IndexIcons.Play, null, tint = p.onControl, modifier = Modifier.size(28.dp)) }
                }
                LabelledCell(IndexIcons.Queue, "Heard", "Heard on radio", onOpenHeard, modifier = Modifier.weight(1f))
            }
            if (live.proxied) {
                val download = live.download
                val tint = if (download.enabled) p.accent else p.textMuted
                val shape = RoundedCornerShape(IndexRules.BUTTON_RADIUS.dp)
                Box(
                    Modifier.align(Alignment.CenterHorizontally).padding(top = 20.dp).size(IndexRules.TOUCH_MIN.dp)
                        .clip(shape).border(1.5.dp, tint, shape)
                        .clickable(enabled = download.enabled, role = Role.Button) { live.now?.playId?.let(radio::download) }
                        .semantics { contentDescription = IndexRadioRules.downloadDescription(download) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(IndexIcons.Get, null, tint = tint, modifier = Modifier.size(IndexRules.ICON_INLINE.dp))
                }
            }
            live.message?.let {
                IndexMuted(it, Modifier.fillMaxWidth().padding(horizontal = IndexRules.GUTTER.dp, vertical = 12.dp).semantics { liveRegion = LiveRegionMode.Polite })
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun StationChevron(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier) {
    val p = LocalPalette.current
    Box(
        modifier.size(IndexRules.TOUCH_MIN.dp).clip(CircleShape).background(p.surface.copy(alpha = 0.88f))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = p.text, modifier = Modifier.size(IndexRules.ICON.dp))
    }
}

/** A transport cell with its word under the glyph (mono caps, `textMuted`), 48dp to touch. */
@Composable
private fun LabelledCell(
    icon: ImageVector, word: String, label: String, onClick: () -> Unit,
    tint: androidx.compose.ui.graphics.Color = LocalPalette.current.text, modifier: Modifier = Modifier,
) {
    Column(
        modifier.heightIn(min = IndexRules.TOUCH_MIN.dp).clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = label },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.padding(top = 4.dp).size(IndexRules.ICON.dp))
        IndexLabel(word, Modifier.padding(top = 4.dp, bottom = 4.dp), color = if (tint == LocalPalette.current.text) LocalPalette.current.textMuted else tint)
    }
}

/** The explanation under the song when there is no Get (no titles, unmatched title, relay off, unreachable): the same words as every theme. */
@Composable
private fun LiveNote(now: RadioNow, proxied: Boolean) {
    val words = when (now.state) {
        RadioNowState.Ok, RadioNowState.Idle -> null
        else -> radioNowText(now, proxied)
    } ?: return
    IndexMuted(words, Modifier.padding(top = 4.dp))
}
