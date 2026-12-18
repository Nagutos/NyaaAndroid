package com.nagutos.nyaaandroid.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nagutos.nyaaandroid.R
import com.nagutos.nyaaandroid.model.TorrentUI
import com.nagutos.nyaaandroid.ui.helpers.simpleVerticalScrollbar

/** Nyaa answers 403 past this page. */
private const val MAX_PAGE = 100

private val MIN_CARD_WIDTH = 360.dp

@Composable
fun TorrentList(
    torrents: List<TorrentUI>,
    currentPage: Int,
    onTorrentClick: (String) -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    favoriteIds: Set<String>,
    onToggleFavorite: (TorrentUI) -> Unit
) {
    val listState = rememberLazyListState()

    CardRows(
        items = torrents,
        key = { it.id },
        state = listState,
        contentPadding = PaddingValues(bottom = 80.dp, top = 8.dp, start = 8.dp, end = 8.dp),
        modifier = Modifier.simpleVerticalScrollbar(listState),
        card = { torrent, modifier ->
            TorrentItem(
                torrent = torrent,
                isFavorite = favoriteIds.contains(torrent.id),
                onToggleFavorite = { onToggleFavorite(torrent) },
                onClick = { onTorrentClick(torrent.detailUrl) },
                modifier = modifier
            )
        }
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
                horizontalArrangement = Arrangement.Center, // Centré
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onPrevious,
                    enabled = currentPage > 1,
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = stringResource(R.string.cd_previous))
                }

                Spacer(modifier = Modifier.width(16.dp))

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = stringResource(R.string.page_label, currentPage),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }

                Spacer(modifier = Modifier.width(16.dp))

                IconButton(
                    onClick = onNext,
                    enabled = currentPage < MAX_PAGE,
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = stringResource(R.string.cd_next))
                }
            }
        }
    }
}

/**
 * Cards side by side when there is room (landscape, tablets): rows of a plain list rather than
 * a grid, so the scrollbar keeps counting one item per row. [footer] goes after the cards.
 */
@Composable
fun <T> CardRows(
    items: List<T>,
    key: (T) -> Any,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    card: @Composable (item: T, modifier: Modifier) -> Unit,
    footer: LazyListScope.() -> Unit = {}
) {
    BoxWithConstraints {
        val columns = (maxWidth / MIN_CARD_WIDTH).toInt().coerceIn(1, 2)
        LazyColumn(
            state = state,
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = modifier
        ) {
            items(items = items.chunked(columns), key = { key(it.first()) }) { row ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.height(IntrinsicSize.Min)
                ) {
                    row.forEach { item -> card(item, Modifier.weight(1f).fillMaxHeight()) }
                    // Keep a lone last card at half width, like the ones above it.
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            footer()
        }
    }
}
