package com.nagutos.nyaaandroid.ui.components

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nagutos.nyaaandroid.R
import com.nagutos.nyaaandroid.data.local.entity.SavedSearch
import com.nagutos.nyaaandroid.model.NyaaSite
import com.nagutos.nyaaandroid.ui.helpers.categoriesOf

private val SORT_OPTIONS = listOf(
    R.string.sort_date to "id",
    R.string.sort_size to "size",
    R.string.sort_seeders to "seeders",
    R.string.sort_leechers to "leechers",
    R.string.sort_completed to "downloads",
)

// Nyaa "f=" filter param: 0 = no filter, 1 = no remakes, 2 = trusted only.
private val FILTER_OPTIONS = listOf(
    R.string.search_filter_none to 0,
    R.string.search_filter_no_remakes to 1,
    R.string.search_filter_trusted to 2,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AdvancedSearchDialog(
    initialQuery: String,
    initialUser: String,
    initialCategory: String,
    initialSort: String,
    initialOrder: String,
    initialFilter: Int,
    site: NyaaSite,
    savedSearches: List<SavedSearch>,
    onDismiss: () -> Unit,
    onSearch: (String, String, String, String, Int, String) -> Unit,
    onSaveSearch: (SavedSearch) -> Unit,
    onDeleteSearch: (SavedSearch) -> Unit,
    // Null while release alerts are off in the settings: there is nothing to turn on per search.
    onToggleAlerts: ((SavedSearch) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var query by rememberSaveable { mutableStateOf(initialQuery) }
    var uploader by rememberSaveable { mutableStateOf(initialUser) }
    var selectedCategory by rememberSaveable { mutableStateOf(initialCategory.ifBlank { "0_0" }) }
    var selectedSort by rememberSaveable { mutableStateOf(SORT_OPTIONS.firstOrNull { it.second == initialSort }?.second ?: "id") }
    var isDescending by rememberSaveable { mutableStateOf(initialOrder != "asc") }
    var selectedFilter by rememberSaveable { mutableStateOf(initialFilter) }
    var showSaveDialog by rememberSaveable { mutableStateOf(false) }
    // A TextFieldValue, so a rename can open with the old name selected and be typed over.
    var filterLabel by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
    // The saved search being renamed; null when the dialog saves a new one.
    var renamingId by rememberSaveable { mutableStateOf<Int?>(null) }
    val context = LocalContext.current
    val resources = LocalResources.current

    val submit = {
        onSearch(query, selectedCategory, selectedSort, if (isDescending) "desc" else "asc", selectedFilter, uploader)
    }

    val mainCategories = categoriesOf(site)
    val selectedMainId = selectedCategory.substringBefore("_")
    val selectedMain = mainCategories.firstOrNull { it.id == selectedMainId } ?: mainCategories.first()

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // --- Header ---
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.search_dialog_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_cancel))
                }
            }

            // --- Keywords ---
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text(stringResource(R.string.search_keywords)) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_reset))
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { submit() }),
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // --- Uploader (Nyaa u= param), right under the keywords for quick access ---
            OutlinedTextField(
                value = uploader,
                onValueChange = { uploader = it },
                label = { Text(stringResource(R.string.search_uploader)) },
                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                trailingIcon = {
                    if (uploader.isNotEmpty()) {
                        IconButton(onClick = { uploader = "" }) {
                            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_reset))
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { submit() }),
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // --- Category: main then sub ---
            SectionLabel(stringResource(R.string.search_category))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                mainCategories.forEach { main ->
                    val selected = main.id == selectedMainId
                    FilterChip(
                        selected = selected,
                        onClick = { selectedCategory = "${main.id}_0" },
                        label = { Text(stringResource(main.labelRes)) },
                        leadingIcon = if (selected) {
                            { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                        } else null
                    )
                }
            }
            if (selectedMain.subs.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // "Tous" chip for the whole main category (code X_0)
                    val allSelected = selectedCategory == "${selectedMain.id}_0"
                    FilterChip(
                        selected = allSelected,
                        onClick = { selectedCategory = "${selectedMain.id}_0" },
                        label = { Text(stringResource(R.string.subcategory_all)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    )
                    selectedMain.subs.forEach { sub ->
                        FilterChip(
                            selected = selectedCategory == sub.code,
                            onClick = { selectedCategory = sub.code },
                            label = { Text(stringResource(sub.labelRes)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        )
                    }
                }
            }

            // --- Sort ---
            SectionLabel(stringResource(R.string.search_sort_by))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SORT_OPTIONS.forEach { (labelRes, code) ->
                    FilterChip(
                        selected = selectedSort == code,
                        onClick = { selectedSort = code },
                        label = { Text(stringResource(labelRes)) }
                    )
                }
            }

            // --- Quality filter (Nyaa f= param) ---
            SectionLabel(stringResource(R.string.search_filter_label))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FILTER_OPTIONS.forEach { (labelRes, code) ->
                    FilterChip(
                        selected = selectedFilter == code,
                        onClick = { selectedFilter = code },
                        label = { Text(stringResource(labelRes)) }
                    )
                }
            }

            // --- Order ---
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = isDescending,
                    onClick = { isDescending = true },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    icon = { Icon(Icons.Default.ArrowDownward, contentDescription = null, modifier = Modifier.size(18.dp)) }
                ) { Text(stringResource(R.string.order_descending)) }
                SegmentedButton(
                    selected = !isDescending,
                    onClick = { isDescending = false },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    icon = { Icon(Icons.Default.ArrowUpward, contentDescription = null, modifier = Modifier.size(18.dp)) }
                ) { Text(stringResource(R.string.order_ascending)) }
            }

            // --- Saved filters (moved to the bottom for easy thumb reach on mobile) ---
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionLabel(stringResource(R.string.search_quick_filters))
                Spacer(Modifier.weight(1f))
                TextButton(
                    onClick = { showSaveDialog = true },
                    enabled = query.isNotEmpty()
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.search_save_filters))
                }
            }
            if (savedSearches.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.search_quick_filters_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    savedSearches.forEach { saved ->
                        SavedSearchChip(
                            saved = saved,
                            // Alerts off in the settings: muting one search would change nothing.
                            showAlerts = onToggleAlerts != null,
                            onClick = {
                                query = saved.query
                                selectedCategory = saved.category.ifBlank { "0_0" }
                                selectedSort = saved.sort
                                isDescending = saved.order != "asc"
                                selectedFilter = saved.filter
                                uploader = saved.user
                            },
                            onRename = {
                                renamingId = saved.id
                                filterLabel = TextFieldValue(saved.label, selection = TextRange(0, saved.label.length))
                                showSaveDialog = true
                            },
                            // Keyword-less searches cannot be saved, so they cannot replace one either.
                            onReplace = if (query.isNotEmpty()) {
                                {
                                    onSaveSearch(saved.copy(
                                        query = query,
                                        category = selectedCategory,
                                        sort = selectedSort,
                                        order = if (isDescending) "desc" else "asc",
                                        filter = selectedFilter,
                                        user = uploader.trim()
                                    ))
                                    Toast.makeText(context, resources.getString(R.string.search_filter_updated, saved.label), Toast.LENGTH_SHORT).show()
                                }
                            } else null,
                            onToggleAlerts = { onToggleAlerts?.invoke(saved) },
                            onDelete = { onDeleteSearch(saved) }
                        )
                    }
                }
            }

            // --- Bottom actions: reset + search only ---
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        query = ""
                        uploader = ""
                        selectedCategory = "0_0"
                        selectedSort = "id"
                        isDescending = true
                        selectedFilter = 0
                    },
                    modifier = Modifier.height(48.dp)
                ) { Text(stringResource(R.string.action_reset)) }

                Button(
                    onClick = submit,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.action_search))
                }
            }
        }
    }

    if (showSaveDialog) {
        val renaming = savedSearches.find { it.id == renamingId }
        val close = {
            filterLabel = TextFieldValue()
            renamingId = null
            showSaveDialog = false
        }
        AlertDialog(
            onDismissRequest = close,
            title = { Text(stringResource(R.string.search_name_filter)) },
            text = {
                val focus = remember { FocusRequester() }
                LaunchedEffect(Unit) { focus.requestFocus() }
                OutlinedTextField(
                    value = filterLabel,
                    onValueChange = { filterLabel = it },
                    modifier = Modifier.focusRequester(focus),
                    label = { Text(stringResource(R.string.search_filter_name_hint)) },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveSearch(
                            renaming?.copy(label = filterLabel.text.trim()) ?: SavedSearch(
                                label = filterLabel.text.trim(),
                                query = query,
                                category = selectedCategory,
                                sort = selectedSort,
                                order = if (isDescending) "desc" else "asc",
                                site = site.name,
                                filter = selectedFilter,
                                user = uploader.trim()
                            )
                        )
                        close()
                    },
                    enabled = filterLabel.text.isNotBlank()
                ) { Text(stringResource(R.string.search_save_filters)) }
            },
            dismissButton = {
                TextButton(onClick = close) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/**
 * A saved search: a tap applies it, a long press opens its options. Its icon only shows whether
 * its alerts are muted, so the chip has no small separate touch targets.
 */
@Composable
private fun SavedSearchChip(
    saved: SavedSearch,
    showAlerts: Boolean,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onReplace: (() -> Unit)?,
    onToggleAlerts: () -> Unit,
    onDelete: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    val optionsLabel = stringResource(R.string.search_filter_options)
    Box {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .combinedClickable(
                    role = Role.Button,
                    onLongClickLabel = optionsLabel,
                    onLongClick = { menuOpen = true },
                    onClick = onClick
                )
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.heightIn(min = 40.dp).padding(horizontal = 12.dp)
            ) {
                val muted = showAlerts && !saved.alerts
                Icon(
                    if (muted) Icons.Default.NotificationsOff else Icons.Default.Bookmark,
                    contentDescription = if (muted) stringResource(R.string.cd_alerts_muted) else null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(saved.label, style = MaterialTheme.typography.labelLarge)
            }
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_rename)) },
                leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                onClick = { menuOpen = false; onRename() }
            )
            if (onReplace != null) DropdownMenuItem(
                text = { Text(stringResource(R.string.search_filter_replace)) },
                leadingIcon = { Icon(Icons.Default.Sync, contentDescription = null) },
                onClick = { menuOpen = false; onReplace() }
            )
            if (showAlerts) DropdownMenuItem(
                text = { Text(stringResource(if (saved.alerts) R.string.alerts_mute else R.string.alerts_unmute)) },
                leadingIcon = {
                    Icon(if (saved.alerts) Icons.Default.NotificationsOff else Icons.Default.Notifications, contentDescription = null)
                },
                onClick = { menuOpen = false; onToggleAlerts() }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.cd_delete)) },
                leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) },
                onClick = { menuOpen = false; onDelete() }
            )
        }
    }
}
