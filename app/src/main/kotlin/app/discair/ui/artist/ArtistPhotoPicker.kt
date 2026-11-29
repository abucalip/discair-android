package app.discair.ui.artist

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.discair.model.ArtistPhotoOption
import app.discair.model.ArtistPhotoOptions
import app.discair.ui.common.LocalImageLoader
import app.discair.ui.common.LocalRepository
import app.discair.ui.common.Target
import coil3.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ArtistPhotoButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.heightIn(min = Target).clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Change artist photo" },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "Change photo",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.88f))
                .padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArtistPhotoPickerSheet(
    artistName: String,
    onChanged: () -> Unit,
    onDismiss: () -> Unit,
) {
    val repo = LocalRepository.current
    val scope = rememberCoroutineScope()
    var payload by remember(artistName) { mutableStateOf<ArtistPhotoOptions?>(null) }
    var loading by remember(artistName) { mutableStateOf(true) }
    var error by remember(artistName) { mutableStateOf<String?>(null) }

    LaunchedEffect(artistName) {
        loading = true
        error = null
        payload = try {
            withContext(Dispatchers.IO) { repo.artistImageOptions(artistName) }
        } catch (_: Exception) {
            error = "Could not load artist photos."
            null
        }
        loading = false
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Text(
                "Choose an artist photo",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                "The photo you pick is used on every screen.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 12.dp),
            )
            val chosenUrl = payload?.chosen?.artworkUrl
            val options = payload?.options.orEmpty()
            when {
                loading -> Text(
                    "Loading photos…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
                options.isEmpty() -> Text(
                    error ?: "No artist photos found from Deezer, Apple Music, or Wikipedia.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
                else -> LazyVerticalGrid(
                    GridCells.Adaptive(104.dp),
                    Modifier.heightIn(max = 420.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(options, key = { it.artworkUrl }) { option: ArtistPhotoOption ->
                        val isSelected = option.artworkUrl == chosenUrl
                        Column(
                            Modifier.heightIn(min = Target).clickable(role = Role.Button) {
                                scope.launch {
                                    try {
                                        withContext(Dispatchers.IO) {
                                            repo.setArtistImageChoice(artistName, option.artworkUrl, option.source)
                                        }
                                        onChanged()
                                        onDismiss()
                                    } catch (_: Exception) {
                                        error = "Could not save the choice. Try again."
                                    }
                                }
                            }.semantics {
                                selected = isSelected
                                contentDescription = if (isSelected) "${option.source}, current photo" else option.source
                            },
                        ) {
                            Box(
                                Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .border(
                                        BorderStroke(if (isSelected) 3.dp else 0.dp, MaterialTheme.colorScheme.primary),
                                        RoundedCornerShape(8.dp),
                                    ),
                            ) {
                                AsyncImage(
                                    option.artworkUrl,
                                    null,
                                    imageLoader = LocalImageLoader.current,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                                )
                            }
                            Text(
                                option.source,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                    }
                }
            }
            error?.let { msg ->
                if (options.isNotEmpty()) {
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp))
                }
            }
            TextButton(
                onClick = {
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) { repo.clearArtistImageChoice(artistName) }
                            onChanged()
                            onDismiss()
                        } catch (_: Exception) {
                            error = "Could not reset the photo. Try again."
                        }
                    }
                },
                enabled = chosenUrl != null,
                modifier = Modifier.heightIn(min = Target).padding(vertical = 8.dp),
            ) {
                Text("Use automatic photo")
            }
        }
    }
}
