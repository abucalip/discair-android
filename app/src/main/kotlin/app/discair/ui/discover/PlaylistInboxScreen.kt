package app.discair.ui.discover

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import app.discair.R
import app.discair.model.AcquisitionJob
import app.discair.model.GetState
import app.discair.model.InboxDownload
import app.discair.model.InboxEdition
import app.discair.model.InboxTrack
import app.discair.model.inboxDownloadActive
import app.discair.model.inboxDownloadRetryable
import app.discair.model.statusInfo
import app.discair.net.ConnectionFailure
import app.discair.net.classifyException
import app.discair.player.QueueItem
import app.discair.ui.LocalBottomClearance
import app.discair.ui.common.ArtIcons
import app.discair.ui.common.BackBar
import app.discair.ui.common.Button
import app.discair.ui.common.GetButton
import app.discair.ui.common.Load
import app.discair.ui.common.LocalAcquisitions
import app.discair.ui.common.LocalRepository
import app.discair.ui.common.OutlinedButton
import app.discair.ui.common.OutlinedIconButton
import app.discair.ui.common.PageHeading
import app.discair.ui.common.rememberLoad
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun PlaylistInboxPage(onOpen: (Long) -> Unit) {
    val repo = LocalRepository.current
    val inbox = rememberLoad(repo) { repo.playlistInbox() }
    when (val state = inbox.state) {
        Load.Loading -> InboxStatus("Loading playlists…")
        is Load.Failed -> InboxStatus(state.failure.message, inbox.reload)
        is Load.Ready -> {
            val playlists = state.value
            if (playlists.items.isEmpty()) {
                InboxStatus(
                    if (playlists.state == "unconfigured") "Connect ListenBrainz in Settings to receive playlists."
                    else "No playlists have arrived yet.",
                )
            } else {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp,
                        bottom = 24.dp + LocalBottomClearance.current),
                ) {
                    items(playlists.items, key = { it.id }) { edition ->
                        Row(
                            Modifier.fillMaxWidth().clickable(role = Role.Button) { onOpen(edition.id) }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            EditionSleeve(edition, Modifier.weight(0.8f).widthIn(max = 160.dp)
                                .aspectRatio(1f).clip(MaterialTheme.shapes.small))
                            Column(Modifier.weight(1.2f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(edition.displayTitle, style = MaterialTheme.typography.titleLarge,
                                    maxLines = 3, overflow = TextOverflow.Ellipsis)
                                EditionMetadata(edition)
                            }
                            Icon(ArtIcons.Chevron, null, Modifier.size(18.dp))
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun EditionSleeve(edition: InboxEdition, modifier: Modifier) {
    val cover = if (edition.source == "cf") R.drawable.inbox_picks else R.drawable.inbox_grooves
    Image(painterResource(cover), contentDescription = null, modifier, contentScale = ContentScale.Crop)
}

@Composable
internal fun InboxEditionScreen(id: Long, onBack: () -> Unit, onPlay: (List<QueueItem>) -> Unit) {
    val repo = LocalRepository.current
    MatchedTracksScreen(id, "Playlist Inbox", { repo.inboxEdition(id) },
        { position -> repo.downloadInboxTrack(id, position) }, onBack, onPlay,
        artwork = { EditionSleeve(it, Modifier.fillMaxWidth().aspectRatio(3.6f)) },
    ) { EditionMetadata(it) }
}

@Composable
internal fun RadioMixDetailScreen(id: String, onBack: () -> Unit, onPlay: (List<QueueItem>) -> Unit) {
    val repo = LocalRepository.current
    val scope = rememberCoroutineScope()
    var mixState by remember(repo, id) { mutableStateOf<app.discair.model.RadioMix?>(null) }
    var actionBusy by remember(repo, id) { mutableStateOf(false) }
    var actionNotice by remember(repo, id) { mutableStateOf<String?>(null) }
    var reloadTick by remember(repo, id) { mutableIntStateOf(0) }

    MatchedTracksScreen(
        id = id,
        label = "Mix",
        load = {
            val fresh = repo.radioMix(id)
            check(fresh.state == "ready") { fresh.explanation }
            mixState = fresh
            fresh.edition()
        },
        download = { position -> repo.downloadRadioMixTrack(id, position) },
        onBack = onBack,
        onPlay = onPlay,
        externalRefresh = reloadTick,
        extraActions = { currentEdition ->
            val mix = mixState
            val hasOwned = (currentEdition.ownedCount ?: 0) > 0
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        if (!actionBusy) {
                            actionBusy = true
                            actionNotice = null
                            scope.launch {
                                try {
                                    if (mix?.pinned == true) {
                                        withContext(Dispatchers.IO) { repo.unpinRadioMix(id) }
                                        actionNotice = "Removed from Saved Mixes."
                                    } else {
                                        val datedTitle = RadioMixRules.savedMixTitle(
                                            kind = mix?.kind ?: "discovery",
                                            tag = null,
                                            serverTitle = mix?.title,
                                        )
                                        val saved = withContext(Dispatchers.IO) {
                                            repo.pinRadioMix(id, app.discair.model.PinRadioMixRequest(title = datedTitle, autoExport = true))
                                        }
                                        actionNotice = if (saved.status == "exported") {
                                            "Saved · already in Navidrome."
                                        } else {
                                            "Saved to Mixes · exports to Navidrome once all tracks are owned."
                                        }
                                    }
                                    reloadTick++
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    actionNotice = classifyException(e, networkAvailable = true).message
                                } finally {
                                    actionBusy = false
                                }
                            }
                        }
                    },
                    enabled = !actionBusy,
                ) {
                    Text(if (mix?.pinned == true) "Remove saved" else "Save mix")
                }
                OutlinedButton(
                    onClick = {
                        if (!actionBusy) {
                            actionBusy = true
                            actionNotice = null
                            scope.launch {
                                try {
                                    val exported = withContext(Dispatchers.IO) { repo.exportRadioMix(id) }
                                    actionNotice = "Exported ${exported.savedCount} owned tracks to a private Navidrome playlist."
                                    reloadTick++
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    actionNotice = classifyException(e, networkAvailable = true).message
                                } finally {
                                    actionBusy = false
                                }
                            }
                        }
                    },
                    enabled = !actionBusy && hasOwned && mix?.saved != true,
                ) {
                    Text(if (mix?.saved == true) "Exported to Navidrome" else "Export to Navidrome")
                }
            }
            actionNotice?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        },
    ) {
        val statusText = mixState?.statusLabel
            ?: it.ownedCount?.let { count -> "$count of ${it.totalCount} owned" }
            ?: "${it.totalCount} tracks · Ownership unavailable"
        Text(statusText)
    }
}

@Composable
private fun MatchedTracksScreen(
    id: Any, label: String, load: () -> InboxEdition, download: (Int) -> InboxDownload,
    onBack: () -> Unit, onPlay: (List<QueueItem>) -> Unit,
    artwork: (@Composable (InboxEdition) -> Unit)? = null,
    externalRefresh: Int = 0,
    extraActions: (@Composable (InboxEdition) -> Unit)? = null,
    metadata: @Composable (InboxEdition) -> Unit,
) {
    val repo = LocalRepository.current
    val hub = LocalAcquisitions.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    var edition by remember(repo, id) { mutableStateOf<InboxEdition?>(null) }
    var refreshProblem by remember(repo, id) { mutableStateOf<String?>(null) }
    var refresh by remember(repo, id) { mutableIntStateOf(0) }
    val actions = remember(repo, id) { mutableStateMapOf<Int, InboxAction>() }

    LaunchedEffect(repo, id, lifecycle, refresh, externalRefresh) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var ownershipChecks = 0
            while (true) {
                try {
                    val fresh = withContext(Dispatchers.IO) { load() }
                    for (track in fresh.tracks) {
                        val action = actions[track.position] as? InboxAction.Result ?: continue
                        val attached = action.reply.acquisitionKey != null && track.acquisitionKey != null
                        val keepRetryMessage = inboxDownloadRetryable(action.reply.status) &&
                            action.reply.status == track.acquisitionStatus
                        if (track.matchState == "owned" || (attached && track.acquisitionStatus != null && !keepRetryMessage)) {
                            actions.remove(track.position)
                        }
                    }
                    edition = fresh
                    refreshProblem = null
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    refreshProblem = classifyException(e, networkAvailable = true).message
                }

                val statuses = edition?.tracks.orEmpty().mapNotNull { track ->
                    track.downloadStatus(actions[track.position])
                }
                if (statuses.any(::inboxDownloadActive)) {
                    delay(5_000)
                } else if (statuses.any { it == "imported" || it == "owned" } && ownershipChecks++ < 8) {
                    delay(15_000)
                } else {
                    break
                }
            }
        }
    }

    var playing by remember(repo, id) { mutableStateOf(false) }
    val currentEdition = edition
    val tracking = currentEdition?.tracks.orEmpty().any { track ->
        inboxDownloadActive(track.downloadStatus(actions[track.position]))
    }
    if (tracking) {
        LifecycleStartEffect(hub) {
            hub.watch()
            onStopOrDispose { hub.unwatch() }
        }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        BackBar(onBack, label)
        if (currentEdition == null) {
            val problem = refreshProblem
            if (problem == null) InboxStatus(if (label == "Mix") "Loading mix…" else "Loading playlist…")
            else InboxStatus(problem) { refresh++ }
        } else {
            val playback = remember(currentEdition) { currentEdition.playbackItems() }
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp + LocalBottomClearance.current),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (artwork != null) item { artwork(currentEdition) }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        PageHeading(currentEdition.displayTitle, large = true)
                        metadata(currentEdition)
                        Row(verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                if (!playing) {
                                    playing = true
                                    scope.launch {
                                        try {
                                            val fresh = withContext(Dispatchers.IO) { load() }
                                            edition = fresh
                                            val items = fresh.playbackItems()
                                            if (items.isNotEmpty()) {
                                                onPlay(items)
                                                refreshProblem = null
                                            } else refreshProblem = "No confirmed owned tracks are available to play."
                                        } catch (e: CancellationException) {
                                            throw e
                                        } catch (e: Exception) {
                                            refreshProblem = classifyException(e, networkAvailable = true).message
                                        } finally { playing = false }
                                    }
                                }
                            }, enabled = playback.isNotEmpty() && !playing, modifier = Modifier.weight(1f, fill = false)) {
                                Icon(ArtIcons.Play, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (playing) "Checking ownership…" else "Play owned tracks")
                            }
                            OutlinedIconButton(onClick = { refresh++ }, modifier = Modifier.size(48.dp)) {
                                Icon(ArtIcons.Refresh, "Refresh status")
                            }
                        }
                        extraActions?.invoke(currentEdition)
                        refreshProblem?.let { InboxStatus(it) }
                        if (currentEdition.tracks.isEmpty()) Text(if (label == "Mix") "This mix has no tracks." else "This playlist has no tracks.")
                    }
                }
                items(currentEdition.tracks, key = { it.position }) { track ->
                    val action = actions[track.position]
                    val key = track.acquisitionKey ?: (action as? InboxAction.Result)?.reply?.acquisitionKey
                    val job = hub.jobs?.firstOrNull { key?.matches(it) == true }
                    TrackRow(track, action, job, downloadsEnabled = currentEdition.source != "artist_radio") {
                        if (actions[track.position] != action) return@TrackRow
                        actions[track.position] = InboxAction.Pending
                        scope.launch {
                            actions[track.position] = try {
                                InboxAction.Result(withContext(Dispatchers.IO) { download(track.position) })
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                val failure = classifyException(e, networkAvailable = true)
                                InboxAction.Failed(failure.message, (failure as? ConnectionFailure.Server)?.code != 409)
                            }
                            refresh++
                        }
                    }
                }
            }
        }
    }
}

private sealed interface InboxAction {
    data object Pending : InboxAction
    data class Result(val reply: InboxDownload) : InboxAction
    data class Failed(val message: String, val retryable: Boolean) : InboxAction
}

private fun InboxTrack.downloadStatus(action: InboxAction?): String? =
    if (matchState == "owned") null else (action as? InboxAction.Result)?.reply?.status ?: acquisitionStatus

@Composable
private fun EditionMetadata(edition: InboxEdition) {
    val source = when (edition.source) {
        "hosted" -> "ListenBrainz · Created for Me"
        "cf" -> "ListenBrainz · Recommendations"
        "local" -> "Discair"
        else -> "Playlist"
    }
    val date = remember(edition.generatedAt) {
        edition.generatedAt?.let {
            try {
                OffsetDateTime.parse(it).atZoneSameInstant(ZoneId.systemDefault())
                    .format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
            } catch (_: java.time.format.DateTimeParseException) {
                null
            }
        }
    }
    val count = edition.ownedCount?.let { "$it of ${edition.totalCount} owned" }
        ?: "${edition.totalCount} tracks · Ownership unavailable"
    Text(source, style = MaterialTheme.typography.bodySmall)
    Text(date ?: "Generation date unavailable", style = MaterialTheme.typography.bodySmall)
    Text(count, style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun TrackRow(track: InboxTrack, action: InboxAction?, job: AcquisitionJob?, downloadsEnabled: Boolean, onDownload: () -> Unit) {
    val status = track.downloadStatus(action)
    val result = (action as? InboxAction.Result)?.reply
    val failure = action as? InboxAction.Failed
    val liveJob = job?.takeIf { it.status == status }
    val percent = liveJob?.progress?.percent?.toInt()
    val message = when {
        action == InboxAction.Pending -> "Requesting download…"
        failure != null -> failure.message
        status == "imported" || status == "owned" -> "Waiting for library ownership to refresh"
        percent != null -> "${statusInfo(status.orEmpty()).label} · $percent%"
        else -> result?.message ?: liveJob?.error ?: liveJob?.message ?: status?.let { statusInfo(it).label }
    }
    val retry = failure?.retryable ?: (inboxDownloadRetryable(status) ||
        (result?.ok == false && status != "identity_conflict" && !inboxDownloadActive(status)))
    val canDownload = action == null && status == null && track.matchState in setOf("missing", "ambiguous")
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        HorizontalDivider()
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text((track.position + 1).toString().padStart(2, '0'), style = MaterialTheme.typography.labelMedium)
            Column(Modifier.weight(1f)) {
                Text(track.displayTitle, style = MaterialTheme.typography.titleMedium)
                val metadata = listOfNotNull(track.artist, track.album).filter(String::isNotBlank).joinToString(" · ")
                if (metadata.isNotEmpty()) Text(metadata, style = MaterialTheme.typography.bodySmall)
                if (track.matchState != "owned") {
                    Text(when (track.matchState) {
                        "missing" -> "Missing"
                        "ambiguous" -> "Ambiguous match"
                        else -> "Ownership unavailable"
                    }, style = MaterialTheme.typography.labelSmall)
                }
            }
            if (track.matchState == "owned") {
                Row(Modifier.border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.small)
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(ArtIcons.Check, null, Modifier.size(16.dp))
                    Text("Owned", style = MaterialTheme.typography.labelMedium)
                }
            } else if (downloadsEnabled) {
                val getState = inboxSongButtonState(status, message, action == InboxAction.Pending, canDownload, retry)
                if (getState != null) GetButton("track", track.displayTitle, getState, onDownload)
            }
        }
        if (track.matchState != "owned" && message != null) {
            Text(message, style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
    }
}

internal fun inboxSongButtonState(
    status: String?, message: String?, pending: Boolean, canDownload: Boolean, retry: Boolean,
): GetState? = when {
    pending -> GetState.Pending
    retry && status != "dismissed" -> GetState.Failed(message.orEmpty())
    canDownload || retry -> GetState.Idle
    inboxDownloadActive(status) || status == "imported" || status == "owned" -> GetState.Requested(message)
    else -> null
}

@Composable
private fun InboxStatus(message: String, retry: (() -> Unit)? = null) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
        Text(message, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        if (retry != null) OutlinedButton(onClick = retry) { Text("Try again") }
    }
}
