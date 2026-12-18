package com.nagutos.nyaaandroid.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nagutos.nyaaandroid.R
import com.nagutos.nyaaandroid.model.TorrentFile
import com.nagutos.nyaaandroid.ui.theme.NyaaTheme

/** One visible line of the file tree. [path] is its position ("0/3/1"), unique in the tree. */
data class FileRow(val path: String, val depth: Int, val file: TorrentFile)

/** Flattens the tree into the rows to show, so a LazyColumn only composes those on screen. */
fun visibleFileRows(
    files: List<TorrentFile>,
    openFolders: Set<String>,
    parentPath: String = "",
    depth: Int = 0
): List<FileRow> = files.flatMapIndexed { index, file ->
    val path = "$parentPath$index"
    val children = if (path in openFolders) visibleFileRows(file.children, openFolders, "$path/", depth + 1) else emptyList()
    listOf(FileRow(path, depth, file)) + children
}

@Composable
fun FileRowItem(row: FileRow, isOpen: Boolean, onToggle: () -> Unit) {
    val file = row.file
    val folderState = stringResource(if (isOpen) R.string.folder_expanded else R.string.folder_collapsed)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = file.isDirectory, onClick = onToggle)
            .semantics { if (file.isDirectory) stateDescription = folderState }
            .padding(vertical = 6.dp)
            .padding(start = (row.depth * 16).dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = when {
                !file.isDirectory -> Icons.AutoMirrored.Filled.InsertDriveFile
                isOpen -> Icons.Default.FolderOpen
                else -> Icons.Default.Folder
            },
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = if (file.isDirectory) NyaaTheme.colors.folder else MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.width(8.dp))

        Text(
            text = file.name,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontWeight = if (file.isDirectory) FontWeight.Bold else FontWeight.Normal
        )

        if (file.size.isNotEmpty()) {
            Text(
                text = file.size,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp)
            )
        }
    }
}
