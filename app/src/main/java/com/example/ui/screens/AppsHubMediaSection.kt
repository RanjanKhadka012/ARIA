package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import com.example.ui.icons.Description
import com.example.ui.icons.LibraryMusic
import com.example.ui.icons.OpenInNew
import com.example.ui.icons.PlayCircle
import com.example.ui.icons.PlaylistPlay
import com.example.ui.icons.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.google.WorkspaceFileSummary
import com.example.data.google.YouTubeMediaItem

@Composable
internal fun EmptyConnectAppCard(
    title: String,
    description: String,
    onConnect: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = onConnect,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Add Gmail / Google Account")
            }
        }
    }
}

@Composable
internal fun WorkspaceDocsSheetsSection(
    docsEmail: String?,
    sheetsEmail: String?,
    docs: List<WorkspaceFileSummary>,
    sheets: List<WorkspaceFileSummary>,
    hasAccounts: Boolean,
    onRefreshDocs: (String?) -> Unit,
    onRefreshSheets: (String?) -> Unit,
    onNewDocClick: () -> Unit,
    onNewSheetClick: () -> Unit,
    onPreviewFile: (WorkspaceFileSummary) -> Unit,
    onOpenExternal: (WorkspaceFileSummary) -> Unit,
    onAddAccount: () -> Unit
) {
    if (!hasAccounts) {
        EmptyConnectAppCard(
            title = "Connect Google Docs & Sheets",
            description = "Add a Google account to browse, create, read, and update Google Docs and Google Sheets with your chosen default accounts.",
            onConnect = onAddAccount
        )
        return
    }

    var searchQuery by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Docs default: ${docsEmail ?: "None"} · Sheets default: ${sheetsEmail ?: "None"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Filter Docs & Sheets...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = {
                                val q = searchQuery.takeIf { it.isNotBlank() }
                                onRefreshDocs(q)
                                onRefreshSheets(q)
                            },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh Docs and Sheets")
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onNewDocClick,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("new_google_doc_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("New Doc")
                        }
                        Button(
                            onClick = onNewSheetClick,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("new_google_sheet_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("New Sheet")
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "GOOGLE DOCS (${docs.size})",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }

        if (docs.isEmpty()) {
            item {
                Text(
                    text = "No Google Docs loaded. Tap refresh or New Doc.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(docs, key = { "doc_${it.id}" }) { doc ->
                WorkspaceFileCard(
                    file = doc,
                    onPreview = { onPreviewFile(doc) },
                    onOpenExternal = { onOpenExternal(doc) }
                )
            }
        }

        item {
            Text(
                text = "GOOGLE SHEETS (${sheets.size})",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }

        if (sheets.isEmpty()) {
            item {
                Text(
                    text = "No Google Sheets loaded. Tap refresh or New Sheet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(sheets, key = { "sheet_${it.id}" }) { sheet ->
                WorkspaceFileCard(
                    file = sheet,
                    onPreview = { onPreviewFile(sheet) },
                    onOpenExternal = { onOpenExternal(sheet) }
                )
            }
        }
    }
}

@Composable
private fun WorkspaceFileCard(
    file: WorkspaceFileSummary,
    onPreview: () -> Unit,
    onOpenExternal: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f).padding(end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = if (file.isSheet) Icons.Default.TableChart else Icons.Default.Description,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        text = file.name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (file.isSheet) "Google Sheet" else "Google Doc",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = onPreview,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Edit")
                }
                OutlinedButton(
                    onClick = onOpenExternal,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open ${file.name}")
                }
            }
        }
    }
}

@Composable
internal fun YouTubeMediaSection(
    youtubeEmail: String?,
    youtubeMusicEmail: String?,
    musicMode: Boolean,
    items: List<YouTubeMediaItem>,
    hasAccounts: Boolean,
    onSetMusicMode: (Boolean) -> Unit,
    onLoadLibrary: (String) -> Unit,
    onOpenItem: (YouTubeMediaItem) -> Unit,
    onAddAccount: () -> Unit
) {
    if (!hasAccounts) {
        EmptyConnectAppCard(
            title = "Connect YouTube & YouTube Music",
            description = "Add a Google account to access playlists, liked tracks, and launch playback in YouTube or YouTube Music.",
            onConnect = onAddAccount
        )
        return
    }

    var searchQuery by remember { mutableStateOf("") }
    val activeEmail = if (musicMode) youtubeMusicEmail else youtubeEmail

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = !musicMode,
                            onClick = { onSetMusicMode(false) },
                            label = { Text("YouTube") },
                            leadingIcon = { Icon(Icons.Default.PlayCircle, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("youtube_mode_video_chip")
                        )
                        FilterChip(
                            selected = musicMode,
                            onClick = { onSetMusicMode(true) },
                            label = { Text("YouTube Music") },
                            leadingIcon = { Icon(Icons.Default.LibraryMusic, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("youtube_mode_music_chip")
                        )
                    }

                    Text(
                        text = "Active ${if (musicMode) "YouTube Music" else "YouTube"} account: ${activeEmail ?: "None"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = {
                                Text(if (musicMode) "Search songs or artists..." else "Search YouTube...")
                            },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { onLoadLibrary(searchQuery.ifBlank { "liked" }) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(Icons.Default.Search, contentDescription = "Search")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onLoadLibrary("liked") },
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(Icons.Default.Favorite, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (musicMode) "Liked Songs" else "Liked Videos")
                        }
                        OutlinedButton(
                            onClick = { onLoadLibrary("playlists") },
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.PlaylistPlay, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Playlists")
                        }
                    }
                }
            }
        }

        if (items.isEmpty()) {
            item {
                Text(
                    text = "Tap Liked, Playlists, or Search to browse with ${activeEmail ?: "your account"}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(8.dp)
                )
            }
        } else {
            items(items, key = { "${it.isPlaylist}_${it.id}" }) { media ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = media.title,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = media.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Button(
                            onClick = { onOpenItem(media) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = "Play ${media.title}")
                            Spacer(Modifier.width(4.dp))
                            Text("Play")
                        }
                    }
                }
            }
        }
    }
}
