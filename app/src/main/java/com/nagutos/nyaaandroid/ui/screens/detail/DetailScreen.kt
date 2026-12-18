package com.nagutos.nyaaandroid.ui.screens.detail

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nagutos.nyaaandroid.R
import com.nagutos.nyaaandroid.model.NyaaSite
import com.nagutos.nyaaandroid.model.TorrentDetail
import com.nagutos.nyaaandroid.model.torrentIdFromUrl
import androidx.compose.material3.MaterialTheme
import com.nagutos.nyaaandroid.ui.components.FileRowItem
import com.nagutos.nyaaandroid.ui.components.visibleFileRows
import com.nagutos.nyaaandroid.ui.components.StatBox
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Share
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import com.nagutos.nyaaandroid.ui.components.CommentItem
import com.nagutos.nyaaandroid.ui.components.MarkdownText
import com.nagutos.nyaaandroid.ui.components.toTorrentUI
import com.nagutos.nyaaandroid.ui.theme.NyaaTheme


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    url: String,
    onBack: () -> Unit,
    onUploaderClick: (String, NyaaSite) -> Unit,
    viewModel: DetailViewModel = viewModel()
) {

    val favorites by viewModel.favoriteTorrents.collectAsState()
    val currentId = remember(url) { torrentIdFromUrl(url) }
    val isFavorite = favorites.any { it.id == currentId }

    LaunchedEffect(url) {
        // Runs again when the activity is recreated: keep the page already loaded.
        if (viewModel.uiState !is DetailUiState.Success) viewModel.loadDetail(url)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.detail_title), style = MaterialTheme.typography.titleMedium) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding).fillMaxSize()) {

            when (val state = viewModel.uiState) {
                is DetailUiState.Loading -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
                is DetailUiState.Error -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center).padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = stringResource(R.string.detail_error_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                        Text(text = stringResource(state.messageRes), style = MaterialTheme.typography.bodySmall)
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(onClick = { viewModel.loadDetail(url) }) {
                            Text(stringResource(R.string.action_retry))
                        }
                    }
                }
                is DetailUiState.Success -> {
                    TorrentDetailView(
                        detail = state.detail,
                        onUploaderClick = onUploaderClick,
                        isFavorite = isFavorite,
                        url = url,
                        onToggleFavorite = {
                            val torrentUI = state.detail.toTorrentUI(currentId, url)
                            viewModel.toggleFavorite(torrentUI, isFavorite)
                        },
                        onSaveTorrent = { source, dest, onResult ->
                            viewModel.saveTorrentToUri(source, dest, onResult)
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun TorrentDetailView(
        detail: TorrentDetail,
        onUploaderClick: (String, NyaaSite) -> Unit,
        url: String,
        isFavorite: Boolean,
        onToggleFavorite: () -> Unit,
        onSaveTorrent: (String, Uri, (Boolean) -> Unit) -> Unit) {
    val context = LocalContext.current

    // The detail url is absolute (Sukebei-aware); derive the host so relative .torrent links
    // and the share link resolve to the right index. Old relative favorites are always nyaa.si.
    val site = NyaaSite.fromUrl(url)
    val shareUrl = if (url.startsWith("http")) url else "${site.baseUrl}$url"

    // The Storage Access Framework lets the user pick where to save the .torrent — local
    // storage or any remote/cloud provider they have on the device — with no storage
    // permission. We stash the source URL until the destination URI comes back; saveable because
    // the activity can be recreated while the picker is open.
    val copiedMessage = stringResource(R.string.copied)
    val copyHashLabel = stringResource(R.string.action_copy_hash)
    val copyMagnetLabel = stringResource(R.string.action_copy_magnet)
    val savedMessage = stringResource(R.string.download_torrent_saved)
    val errorMessage = stringResource(R.string.download_torrent_error)
    var pendingTorrentUrl by rememberSaveable { mutableStateOf<String?>(null) }
    val saveTorrentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/x-bittorrent")
    ) { uri: Uri? ->
        val source = pendingTorrentUrl
        pendingTorrentUrl = null
        if (uri != null && source != null) {
            onSaveTorrent(source, uri) { success ->
                Toast.makeText(context, if (success) savedMessage else errorMessage, Toast.LENGTH_SHORT).show()
            }
        }
    }

    var openFolders by rememberSaveable { mutableStateOf(emptySet<String>()) }
    val fileRows = remember(detail.fileTree, openFolders) { visibleFileRows(detail.fileTree, openFolders) }

    // No spacedBy: file rows are items too and must stay tight, so sections add their own gap.
    // On wide screens, long lines are hard to read: keep the text column at most 840dp wide,
    // padding the sides so the whole screen still scrolls.
    BoxWithConstraints {
        val side = (maxWidth - MAX_CONTENT_WIDTH).coerceAtLeast(0.dp) / 2 + 16.dp
        LazyColumn(contentPadding = PaddingValues(horizontal = side, vertical = 16.dp)) {
            // --- HERO CARD: title, submitter, stats, hash ---
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        SelectionContainer {
                            Text(
                                text = detail.title,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Submitter and date
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Person,
                                null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(4.dp))

                            val isAnonymous = detail.submitter.isBlank()
                            Text(
                                text = if (isAnonymous) stringResource(R.string.detail_submitter_anonymous) else detail.submitter,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isAnonymous) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable(enabled = !isAnonymous) {
                                    onUploaderClick(detail.submitter, site)
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        // Stats (Size, Seed, Leech, Completed)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            StatBox(
                                label = stringResource(R.string.stat_size),
                                value = detail.totalSize,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            StatBox(
                                label = stringResource(R.string.stat_seeders),
                                value = detail.seeders,
                                color = NyaaTheme.colors.seeder
                            )
                            StatBox(
                                label = stringResource(R.string.stat_leechers),
                                value = detail.leechers,
                                color = NyaaTheme.colors.leecher
                            )
                            StatBox(
                                label = stringResource(R.string.stat_completed),
                                value = detail.completed,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Info hash
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .combinedClickable(
                                    onClickLabel = copyHashLabel,
                                    onLongClickLabel = copyHashLabel,
                                    onClick = { copyToClipboard(context, "hash", detail.infoHash, copiedMessage) },
                                    onLongClick = { copyToClipboard(context, "hash", detail.infoHash, copiedMessage) }
                                )
                        ) {
                            Text(
                                text = stringResource(R.string.detail_hash, detail.infoHash),
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(10.dp),
                                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // --- ACTIONS: magnet + .torrent stacked on the left, favorite + share stacked on the right ---
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Primary download actions, sharing the same filled style.
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (detail.magnetLink.isNotBlank()) {
                            // A Surface rather than a Button: a Button has no long press.
                            Surface(
                                color = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .combinedClickable(
                                        role = Role.Button,
                                        onLongClickLabel = copyMagnetLabel,
                                        onLongClick = { copyToClipboard(context, "magnet", detail.magnetLink, copiedMessage) },
                                        onClick = {
                                            try {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(detail.magnetLink)))
                                            } catch (_: ActivityNotFoundException) {
                                                Toast.makeText(context, R.string.magnet_no_app, Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    )
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(vertical = 12.dp)
                                ) {
                                    Icon(Icons.Default.Download, contentDescription = null)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(stringResource(R.string.action_open_magnet), style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                        if (detail.torrentFile.isNotBlank()) {
                            Button(
                                onClick = {
                                    val fileUrl = normalizeTorrentUrl(detail.torrentFile, site.baseUrl)
                                    pendingTorrentUrl = fileUrl
                                    // Opens the system "create document" picker (local + remote providers).
                                    saveTorrentLauncher.launch(torrentFileName(fileUrl, detail.title))
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(vertical = 12.dp)
                            ) {
                                Icon(Icons.Default.SaveAlt, contentDescription = null)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(stringResource(R.string.action_download_torrent))
                            }
                        }
                    }

                    // Secondary actions, stacked to mirror the two primary buttons.
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalIconButton(
                            onClick = onToggleFavorite,
                            modifier = Modifier.size(52.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        ) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = stringResource(R.string.cd_favorite),
                                tint = if (isFavorite) NyaaTheme.colors.favorite else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilledTonalIconButton(
                            onClick = {
                                val sendIntent = Intent().apply {
                                    action = Intent.ACTION_SEND
                                    putExtra(Intent.EXTRA_TEXT, shareUrl)
                                    type = "text/plain"
                                }
                                val shareIntent = Intent.createChooser(sendIntent, null)
                                context.startActivity(shareIntent)
                            },
                            modifier = Modifier.size(52.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        ) {
                            Icon(
                                Icons.Default.Share,
                                contentDescription = stringResource(R.string.cd_share),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // --- DESCRIPTION ---
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    stringResource(R.string.detail_description),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))

                MarkdownText(
                    markdown = detail.descriptionHtml,
                    modifier = Modifier.padding(16.dp)
                )
            }

            // --- File List ---
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.detail_files),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 16.dp, bottom = 16.dp)
                )
            }

            items(fileRows, key = { it.path }) { row ->
                FileRowItem(
                    row = row,
                    isOpen = row.path in openFolders,
                    onToggle = {
                        openFolders = if (row.path in openFolders) openFolders - row.path else openFolders + row.path
                    }
                )
            }

            // --- COMMENTS ---
            item {
                HorizontalDivider(modifier = Modifier.padding(top = 32.dp, bottom = 16.dp))
                Text(
                    stringResource(R.string.detail_comments_header, detail.comments.size),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            if (detail.comments.isEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        stringResource(R.string.detail_comments_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(detail.comments) { comment ->
                    Spacer(modifier = Modifier.height(16.dp))
                    CommentItem(comment)
                }
            }
        }
    }
}

private val MAX_CONTENT_WIDTH = 840.dp

private fun copyToClipboard(context: Context, label: String, text: String, copiedMessage: String) {
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(label, text))
    // Android 13+ confirms a copy itself.
    if (Build.VERSION.SDK_INT < 33) Toast.makeText(context, copiedMessage, Toast.LENGTH_SHORT).show()
}

/**
 * Nyaa's ".torrent" links are stored relative (e.g. "/download/1234.torrent" or
 * "//nyaa.si/download/..."). Resolve them to an absolute https URL the browser /
 * download manager can open.
 */
private fun normalizeTorrentUrl(raw: String, baseUrl: String): String = when {
    raw.startsWith("http") -> raw
    raw.startsWith("//") -> "https:$raw"
    raw.startsWith("/") -> "$baseUrl$raw"
    else -> "$baseUrl/$raw"
}

/**
 * Derive a safe ".torrent" file name from the download URL (e.g. "/download/123.torrent"),
 * falling back to the torrent title when the URL has no usable name.
 */
private fun torrentFileName(url: String, title: String): String {
    val fromUrl = url.substringAfterLast('/').substringBefore('?')
    val base = if (fromUrl.endsWith(".torrent", ignoreCase = true) && fromUrl.length > ".torrent".length) {
        fromUrl
    } else {
        "${title.take(80)}.torrent"
    }
    // Strip characters that are illegal in file names on the download destination.
    return base.replace(Regex("[\\\\/:*?\"<>|]"), "_")
}

