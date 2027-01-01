package com.nagutos.nyaaandroid.ui.screens.settings

import android.Manifest
import android.app.Activity
import android.os.Build
import com.nagutos.nyaaandroid.alerts.alertsCanShow
import com.nagutos.nyaaandroid.alerts.scheduleReleaseAlerts
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.lifecycle.compose.LifecycleResumeEffect
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.nagutos.nyaaandroid.data.repository.FavoriteRepository
import com.nagutos.nyaaandroid.data.repository.parseBackup
import com.nagutos.nyaaandroid.data.repository.toJson
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nagutos.nyaaandroid.R
import com.nagutos.nyaaandroid.utils.AppLanguage
import com.nagutos.nyaaandroid.utils.AppTheme
import com.nagutos.nyaaandroid.utils.ThemePreferences
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    currentTheme: AppTheme,
    themePreferences: ThemePreferences,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val resources = LocalResources.current
    val currentLanguage by themePreferences.languageFlow.collectAsState(initial = AppLanguage.SYSTEM)
    val sukebeiEnabled by themePreferences.sukebeiEnabledFlow.collectAsState(initial = false)

    val releaseAlerts by themePreferences.releaseAlertsFlow.collectAsState(initial = false)
    val setReleaseAlerts = { enabled: Boolean ->
        scope.launch {
            themePreferences.setReleaseAlerts(enabled)
            scheduleReleaseAlerts(context.applicationContext, enabled)
        }
    }
    val permissionDenied = stringResource(R.string.alerts_permission_denied)
    // Checked again on each return to this screen: the user may have just changed it in Android.
    var canShowAlerts by remember { mutableStateOf(true) }
    LifecycleResumeEffect(Unit) {
        canShowAlerts = alertsCanShow(context)
        onPauseOrDispose {}
    }
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) setReleaseAlerts(true)
        else Toast.makeText(context, permissionDenied, Toast.LENGTH_LONG).show()
    }

    val repository = remember { FavoriteRepository(context.applicationContext) }
    val exportedMessage = stringResource(R.string.backup_exported)
    val exportError = stringResource(R.string.backup_export_error)
    val importError = stringResource(R.string.backup_import_error)
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = runCatching {
                val json = repository.exportBackup().toJson()
                withContext(Dispatchers.IO) {
                    // "wt" truncates: the user may have picked an existing, longer file.
                    context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(json.toByteArray()) }
                        ?: error("Could not open $uri")
                }
            }.isSuccess
            Toast.makeText(context, if (ok) exportedMessage else exportError, Toast.LENGTH_SHORT).show()
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val added = runCatching {
                val text = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { it.readAtMost(MAX_BACKUP_BYTES) }
                        ?: error("Could not open $uri")
                }
                repository.importBackup(parseBackup(text.decodeToString()))
            }.getOrNull()
            val message = if (added == null) importError
                else resources.getString(
                    R.string.backup_imported,
                    resources.getQuantityString(R.plurals.backup_favorites, added.first, added.first),
                    resources.getQuantityString(R.plurals.backup_searches, added.second, added.second)
                )
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .padding(16.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            // --- Appearance ---
            SettingDropdown(
                title = stringResource(R.string.settings_appearance),
                options = listOf(
                    stringResource(R.string.theme_light) to AppTheme.LIGHT,
                    stringResource(R.string.theme_dark) to AppTheme.DARK,
                    stringResource(R.string.theme_amoled) to AppTheme.AMOLED,
                    stringResource(R.string.theme_system) to AppTheme.SYSTEM,
                ),
                selected = currentTheme,
                onSelect = { theme -> scope.launch { themePreferences.setTheme(theme) } }
            )

            Spacer(modifier = Modifier.height(24.dp))

            // --- Language ---
            // Changing the language re-creates the activity so attachBaseContext re-applies
            // the new locale to every resource.
            SettingDropdown(
                title = stringResource(R.string.settings_language),
                options = listOf(
                    stringResource(R.string.language_system) to AppLanguage.SYSTEM,
                    stringResource(R.string.language_english) to AppLanguage.ENGLISH,
                    stringResource(R.string.language_french) to AppLanguage.FRENCH,
                ),
                selected = currentLanguage,
                onSelect = { language ->
                    if (language != currentLanguage) {
                        scope.launch {
                            themePreferences.setLanguage(language)
                            (context as? Activity)?.recreate()
                        }
                    }
                }
            )

            Spacer(modifier = Modifier.height(24.dp))

            // --- Content (Sukebei opt-in) ---
            Text(
                text = stringResource(R.string.settings_content),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(8.dp))
            // The whole row toggles, not only the switch.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(value = sukebeiEnabled, role = Role.Switch) { enabled ->
                        scope.launch { themePreferences.setSukebeiEnabled(enabled) }
                    },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.enable_sukebei),
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                        text = stringResource(R.string.enable_sukebei_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Switch(checked = sukebeiEnabled, onCheckedChange = null)
            }

            Spacer(modifier = Modifier.height(24.dp))

            // --- Release alerts ---
            Text(
                text = stringResource(R.string.settings_alerts),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(value = releaseAlerts, role = Role.Switch) { enabled ->
                        // Android 13+ asks the user before an app may post notifications.
                        if (enabled && Build.VERSION.SDK_INT >= 33) {
                            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            setReleaseAlerts(enabled)
                        }
                    },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.alerts_enable),
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                        text = stringResource(R.string.alerts_enable_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Switch(checked = releaseAlerts, onCheckedChange = null)
            }
            if (releaseAlerts && !canShowAlerts) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.alerts_blocked),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
                TextButton(onClick = {
                    val intent = if (Build.VERSION.SDK_INT >= 26) {
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    } else {
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                    }
                    context.startActivity(intent)
                }) { Text(stringResource(R.string.alerts_open_settings)) }
            }
            Spacer(modifier = Modifier.height(24.dp))

            // --- Backup (cloud backup is off, so this is how favorites survive a new phone) ---
            Text(
                text = stringResource(R.string.settings_backup),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.settings_backup_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = { exportLauncher.launch("nyaaandroid-${SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())}.json") },
                    modifier = Modifier.weight(1f)
                ) { Text(stringResource(R.string.backup_export)) }
                OutlinedButton(
                    // Some file managers label .json as text or as an unknown type.
                    onClick = { importLauncher.launch(arrayOf("application/json", "text/*", "application/octet-stream")) },
                    modifier = Modifier.weight(1f)
                ) { Text(stringResource(R.string.backup_import)) }
            }
        }
    }
}

/** A real backup is a few hundred KB at most; refuse anything far bigger before parsing it. */
private const val MAX_BACKUP_BYTES = 5 * 1024 * 1024

private fun InputStream.readAtMost(limit: Int): ByteArray {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        val n = read(buffer)
        if (n < 0) break
        out.write(buffer, 0, n)
        require(out.size() <= limit) { "Backup file too large" }
    }
    return out.toByteArray()
}

/**
 * A labelled dropdown selector: a read-only field showing the current choice that opens a
 * menu of options. Replaces the old radio rows so each setting takes one compact line.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> SettingDropdown(
    title: String,
    options: List<Pair<String, T>>,
    selected: T,
    onSelect: (T) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = options.firstOrNull { it.second == selected }?.first ?: ""

    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary
    )
    Spacer(modifier = Modifier.height(8.dp))
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it }
    ) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth()
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { (label, value) ->
                val isSelected = value == selected
                DropdownMenuItem(
                    text = { Text(label) },
                    modifier = Modifier.semantics { this.selected = isSelected },
                    onClick = {
                        onSelect(value)
                        expanded = false
                    },
                    trailingIcon = {
                        if (isSelected) Icon(Icons.Default.Check, contentDescription = null)
                    }
                )
            }
        }
    }
}
