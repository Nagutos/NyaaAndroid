package com.nagutos.nyaaandroid.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nagutos.nyaaandroid.R
import com.nagutos.nyaaandroid.model.TorrentUI
import com.nagutos.nyaaandroid.model.NyaaSite
import com.nagutos.nyaaandroid.ui.helpers.UNKNOWN_CATEGORY_COLOR
import com.nagutos.nyaaandroid.ui.helpers.UNKNOWN_CATEGORY_ICON
import com.nagutos.nyaaandroid.ui.helpers.findCategory
import com.nagutos.nyaaandroid.ui.theme.NyaaTheme

@Composable
fun TorrentItem(
    torrent: TorrentUI,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    // Favorites hold the counts of the day they were saved: only the detail page has current ones.
    showStats: Boolean = true
) {
    // Nyaa marks trusted rows green and remake rows red; mirror that with a card border.
    val accentBorder = when {
        torrent.isTrusted -> BorderStroke(1.5.dp, NyaaTheme.colors.seeder)
        torrent.isRemake -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.error)
        else -> null
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = accentBorder,
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .padding(14.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            CategoryAvatar(category = torrent.category, site = NyaaSite.fromUrl(torrent.detailUrl))

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = torrent.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Size + date + trust status
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BadgeInfo(
                        text = torrent.size,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        textColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    if (torrent.isTrusted) {
                        Spacer(modifier = Modifier.width(8.dp))
                        BadgeInfo(
                            text = stringResource(R.string.badge_trusted),
                            color = NyaaTheme.colors.seeder.copy(alpha = 0.18f),
                            textColor = NyaaTheme.colors.seeder
                        )
                    }
                    if (torrent.isRemake) {
                        Spacer(modifier = Modifier.width(8.dp))
                        BadgeInfo(
                            text = stringResource(R.string.badge_remake),
                            color = MaterialTheme.colorScheme.errorContainer,
                            textColor = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = torrent.date,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Seeders / leechers / downloads
                if (showStats) Row(modifier = Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Stat(icon = Icons.Filled.ArrowUpward, label = stringResource(R.string.stat_seeders), value = torrent.seeders, color = NyaaTheme.colors.seeder)
                    Spacer(modifier = Modifier.width(14.dp))
                    Stat(icon = Icons.Filled.ArrowDownward, label = stringResource(R.string.stat_leechers), value = torrent.leechers, color = NyaaTheme.colors.leecher)
                    torrent.downloads?.let { downloads ->
                        Spacer(modifier = Modifier.width(14.dp))
                        Stat(icon = Icons.Filled.Download, label = stringResource(R.string.stat_completed), value = downloads, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = stringResource(R.string.cd_favorite),
                    tint = if (isFavorite) NyaaTheme.colors.favorite else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** Category logo: a colored circle showing an icon or a short label, named for screen readers. */
@Composable
private fun CategoryAvatar(category: String, site: NyaaSite) {
    val found = findCategory(category, site)
    val sub = found?.second
    val name = found?.let { (main, sub) -> "${stringResource(main.labelRes)} - ${stringResource(sub.labelRes)}" } ?: category
    Box(
        modifier = Modifier
            .size(52.dp)
            .background(sub?.color ?: UNKNOWN_CATEGORY_COLOR, CircleShape)
            .semantics { contentDescription = name },
        contentAlignment = Alignment.Center
    ) {
        val badge = sub?.badge
        if (badge != null) {
            // Two characters are the kanji badge, which reads better larger.
            AvatarLabel(badge, fontSize = if (badge.length <= 2) 18.sp else 14.sp)
        } else {
            Icon(
                imageVector = sub?.icon ?: UNKNOWN_CATEGORY_ICON,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(30.dp)
            )
        }
    }
}

@Composable
private fun AvatarLabel(text: String, fontSize: androidx.compose.ui.unit.TextUnit = 14.sp) {
    Text(
        text = text,
        color = Color.White,
        fontWeight = FontWeight.Bold,
        fontSize = fontSize,
        textAlign = TextAlign.Center
    )
}

@Composable
private fun Stat(icon: ImageVector, label: String, value: Int, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = label, tint = color, modifier = Modifier.size(15.dp))
        Spacer(modifier = Modifier.width(3.dp))
        Text(
            text = value.toString(),
            color = color,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}
