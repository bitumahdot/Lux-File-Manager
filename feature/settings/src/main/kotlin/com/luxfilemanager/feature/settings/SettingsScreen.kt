package com.luxfilemanager.feature.settings

import android.content.Intent
import android.os.Build
import android.os.Environment
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Animation
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil.Coil
import com.luxfilemanager.core.theme.LuxTheme
import com.luxfilemanager.core.ui.LuxCard
import com.luxfilemanager.core.util.ExternalOpener
import com.luxfilemanager.domain.model.ThemeMode
import com.luxfilemanager.domain.model.UserPreferences
import com.luxfilemanager.domain.model.ViewMode
import com.luxfilemanager.domain.repository.PreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferencesRepository: PreferencesRepository
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    fun update(transform: (UserPreferences) -> UserPreferences) {
        viewModelScope.launch { preferencesRepository.update(transform) }
    }
}

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val colors = LuxTheme.colors
    val context = LocalContext.current
    var showLicensesDialog by remember { mutableStateOf(false) }

    val hasAllFilesAccess = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        Environment.isExternalStorageManager()
    } else true

    val safLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            onShowMessage("External storage location granted.")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Text("Settings", style = MaterialTheme.typography.headlineMedium)
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item {
                SettingsGroupHeader("Appearance")
                LuxCard(cornerRadius = 22.dp) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SettingsIconBadge(Icons.Outlined.DarkMode, colors.accentIndigo)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("Theme", style = MaterialTheme.typography.titleMedium)
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.elevatedPill)
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            ThemeMode.entries.forEach { mode ->
                                val selected = prefs.themeMode == mode
                                Surface(
                                    shape = RoundedCornerShape(11.dp),
                                    color = if (selected) colors.cardSurface else Color.Transparent,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(11.dp))
                                        .clickable { viewModel.update { it.copy(themeMode = mode) } }
                                ) {
                                    Box(
                                        modifier = Modifier.padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = mode.displayName,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (selected) MaterialTheme.colorScheme.onSurface else colors.secondaryLabel
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                SettingsGroupHeader("Browsing & Performance")
                LuxCard(cornerRadius = 22.dp) {
                    Column {
                        ToggleRow(
                            icon = Icons.Outlined.Visibility,
                            tint = colors.accentBlue,
                            title = "Show hidden files",
                            subtitle = "Display dotfiles and system folders",
                            checked = prefs.showHiddenFiles,
                            onCheckedChange = { v -> viewModel.update { it.copy(showHiddenFiles = v) } }
                        )
                        SettingsDivider()
                        ToggleRow(
                            icon = Icons.Outlined.GridView,
                            tint = colors.imagesAmber,
                            title = "Default to Grid view",
                            subtitle = "Open folders as thumbnail grids",
                            checked = prefs.defaultViewMode == ViewMode.GRID,
                            onCheckedChange = { v ->
                                viewModel.update { it.copy(defaultViewMode = if (v) ViewMode.GRID else ViewMode.LIST) }
                            }
                        )
                        SettingsDivider()
                        ToggleRow(
                            icon = Icons.Outlined.Memory,
                            tint = colors.downloadsGreen,
                            title = "Compact density mode",
                            subtitle = "Tighter rows tuned for 2GB RAM & smaller screens",
                            checked = prefs.compactMode,
                            onCheckedChange = { v -> viewModel.update { it.copy(compactMode = v) } }
                        )
                        SettingsDivider()
                        ToggleRow(
                            icon = Icons.Outlined.Animation,
                            tint = colors.videosPurple,
                            title = "Reduce animations",
                            subtitle = "Also honors system animator duration scale",
                            checked = prefs.reduceAnimations,
                            onCheckedChange = { v -> viewModel.update { it.copy(reduceAnimations = v) } }
                        )
                        SettingsDivider()
                        ToggleRow(
                            icon = Icons.Outlined.Vibration,
                            tint = colors.audioRose,
                            title = "Haptic feedback",
                            subtitle = "Subtle taps on navigation and selection",
                            checked = prefs.hapticFeedbackEnabled,
                            onCheckedChange = { v -> viewModel.update { it.copy(hapticFeedbackEnabled = v) } }
                        )
                    }
                }
            }

            item {
                SettingsGroupHeader("Storage & Permissions")
                LuxCard(cornerRadius = 22.dp) {
                    Column {
                        ActionRow(
                            icon = Icons.Outlined.Security,
                            tint = if (hasAllFilesAccess) colors.successGreen else colors.warningOrange,
                            title = "All Files Access",
                            subtitle = if (hasAllFilesAccess) "Granted for full local file management"
                            else "Optional: needed to browse non-media folders directly",
                            onClick = { ExternalOpener.openAllFilesPermissionSettings(context) }
                        )
                        SettingsDivider()
                        ActionRow(
                            icon = Icons.Outlined.FolderOpen,
                            tint = colors.accentBlue,
                            title = "Add SD Card / USB OTG Folder",
                            subtitle = "Grant persistent access via Storage Access Framework",
                            onClick = { safLauncher.launch(null) }
                        )
                        SettingsDivider()
                        ActionRow(
                            icon = Icons.Outlined.CleaningServices,
                            tint = colors.archivesSlate,
                            title = "Clear Thumbnail Cache",
                            subtitle = "Free temporary image & video preview memory",
                            onClick = {
                                Coil.imageLoader(context).memoryCache?.clear()
                                onShowMessage("Thumbnail cache cleared.")
                            }
                        )
                    }
                }
            }

            item {
                SettingsGroupHeader("Privacy & About")
                LuxCard(cornerRadius = 22.dp) {
                    Column {
                        ActionRow(
                            icon = Icons.Outlined.Lock,
                            tint = colors.successGreen,
                            title = "100% Local & Private",
                            subtitle = "Lux File Manager requests no INTERNET permission. Your files never leave your device.",
                            onClick = {}
                        )
                        SettingsDivider()
                        ActionRow(
                            icon = Icons.Outlined.Info,
                            tint = colors.accentBlue,
                            title = "Lux File Manager v1.0.0",
                            subtitle = "Tap to view open-source licenses",
                            onClick = { showLicensesDialog = true }
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(100.dp)) }
        }
    }

    if (showLicensesDialog) {
        AlertDialog(
            onDismissRequest = { showLicensesDialog = false },
            title = { Text("Open Source Components") },
            text = {
                Text(
                    "Built with:\n" +
                        "• Kotlin & Jetpack Compose (Apache 2.0)\n" +
                        "• AndroidX Media3 / ExoPlayer (Apache 2.0)\n" +
                        "• Hilt, Room & DataStore (Apache 2.0)\n" +
                        "• Coil Image Loader (Apache 2.0)\n" +
                        "• Apache Commons Compress (Apache 2.0)\n" +
                        "• XZ for Java by Tukaani (Public Domain)\n" +
                        "• Junrar (UnRAR license)\n\n" +
                        "Released under the MIT License."
                )
            },
            confirmButton = {
                TextButton(onClick = { showLicensesDialog = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun SettingsGroupHeader(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
        color = LuxTheme.colors.secondaryLabel,
        modifier = Modifier.padding(start = 8.dp, bottom = 6.dp)
    )
}

@Composable
private fun SettingsIconBadge(icon: ImageVector, tint: Color) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(tint.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(19.dp))
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 62.dp, end = 16.dp),
        thickness = 0.6.dp,
        color = LuxTheme.colors.subtleDivider
    )
}

@Composable
private fun ToggleRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingsIconBadge(icon, tint)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = LuxTheme.colors.secondaryLabel)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ActionRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingsIconBadge(icon, tint)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = LuxTheme.colors.secondaryLabel)
        }
    }
}
