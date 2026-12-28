package com.luxfilemanager.feature.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil.Coil
import com.luxfilemanager.core.theme.LuxDimens
import com.luxfilemanager.core.theme.LuxTheme
import com.luxfilemanager.core.ui.LuxSurfaceCard
import com.luxfilemanager.core.ui.LuxTopBar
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val palette = LuxTheme.palette
    val context = LocalContext.current
    var showLicensesDialog by remember { mutableStateOf(false) }
    var showPrivacySheet by remember { mutableStateOf(false) }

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
            onShowMessage("External storage connected.")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas)
    ) {
        LuxTopBar(title = "Settings", onBack = onBack)

        LazyColumn(
            contentPadding = PaddingValues(
                horizontal = LuxDimens.ScreenHorizontal,
                vertical = 10.dp
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item {
                GroupTitle("Appearance")
                LuxSurfaceCard(cornerRadius = 22.dp) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconBadge(Icons.Outlined.DarkMode, palette.videosTint)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("Theme", style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CircleShape)
                                .background(palette.surfaceMuted)
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            ThemeMode.entries.forEach { mode ->
                                val selected = prefs.themeMode == mode
                                Surface(
                                    shape = CircleShape,
                                    color = if (selected) palette.surface else Color.Transparent,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(CircleShape)
                                        .clickable { viewModel.update { it.copy(themeMode = mode) } }
                                ) {
                                    Box(modifier = Modifier.padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
                                        Text(
                                            text = mode.displayName,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (selected) palette.inkPrimary else palette.inkSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                GroupTitle("Display & Performance")
                LuxSurfaceCard(cornerRadius = 22.dp) {
                    Column {
                        SettingSwitchRow(
                            icon = Icons.Outlined.Visibility,
                            tint = palette.accent,
                            title = "Show hidden files",
                            subtitle = "Reveal dotfiles and system folders",
                            checked = prefs.showHiddenFiles,
                            onCheckedChange = { v -> viewModel.update { it.copy(showHiddenFiles = v) } }
                        )
                        RowHairline()
                        SettingSwitchRow(
                            icon = Icons.Outlined.GridView,
                            tint = palette.imagesTint,
                            title = "Default to Grid view",
                            subtitle = "Open folders as thumbnail grids",
                            checked = prefs.defaultViewMode == ViewMode.GRID,
                            onCheckedChange = { v ->
                                viewModel.update { it.copy(defaultViewMode = if (v) ViewMode.GRID else ViewMode.LIST) }
                            }
                        )
                        RowHairline()
                        SettingSwitchRow(
                            icon = Icons.Outlined.Memory,
                            tint = palette.success,
                            title = "Compact density mode",
                            subtitle = "Tighter rows ideal for budget phones",
                            checked = prefs.compactMode,
                            onCheckedChange = { v -> viewModel.update { it.copy(compactMode = v) } }
                        )
                        RowHairline()
                        SettingSwitchRow(
                            icon = Icons.Outlined.Animation,
                            tint = palette.videosTint,
                            title = "Reduce animations",
                            subtitle = "Also honors system animator scale",
                            checked = prefs.reduceAnimations,
                            onCheckedChange = { v -> viewModel.update { it.copy(reduceAnimations = v) } }
                        )
                        RowHairline()
                        SettingSwitchRow(
                            icon = Icons.Outlined.Vibration,
                            tint = palette.audioTint,
                            title = "Haptic feedback",
                            subtitle = "Subtle tactile response on tabs & selection",
                            checked = prefs.hapticFeedbackEnabled,
                            onCheckedChange = { v -> viewModel.update { it.copy(hapticFeedbackEnabled = v) } }
                        )
                    }
                }
            }

            item {
                GroupTitle("Storage & Permissions")
                LuxSurfaceCard(cornerRadius = 22.dp) {
                    Column {
                        SettingLinkRow(
                            icon = Icons.Outlined.Security,
                            tint = if (hasAllFilesAccess) palette.success else palette.warning,
                            title = "All Files Access",
                            subtitle = if (hasAllFilesAccess) "Granted" else "Optional — tap to manage in Settings",
                            onClick = { ExternalOpener.openAllFilesPermissionSettings(context) }
                        )
                        RowHairline()
                        SettingLinkRow(
                            icon = Icons.Outlined.FolderOpen,
                            tint = palette.accent,
                            title = "Connect SD Card / USB OTG",
                            subtitle = "Grant persistent Storage Access Framework folder",
                            onClick = { safLauncher.launch(null) }
                        )
                        RowHairline()
                        SettingLinkRow(
                            icon = Icons.Outlined.CleaningServices,
                            tint = palette.archivesTint,
                            title = "Clear Thumbnail Cache",
                            subtitle = "Release decoded preview memory",
                            onClick = {
                                Coil.imageLoader(context).memoryCache?.clear()
                                onShowMessage("Thumbnail cache cleared.")
                            }
                        )
                    }
                }
            }

            item {
                GroupTitle("Privacy & About")
                LuxSurfaceCard(cornerRadius = 22.dp) {
                    Column {
                        SettingLinkRow(
                            icon = Icons.Outlined.Lock,
                            tint = palette.success,
                            title = "100% Local & Private",
                            subtitle = "No INTERNET permission — view live audit",
                            onClick = { showPrivacySheet = true }
                        )
                        RowHairline()
                        SettingLinkRow(
                            icon = Icons.Outlined.Info,
                            tint = palette.accent,
                            title = "Lux Files v1.0.0",
                            subtitle = "View open-source licenses",
                            onClick = { showLicensesDialog = true }
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(60.dp)) }
        }
    }

    if (showPrivacySheet) {
        val hasImages = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        }
        val hasNotif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else true

        ModalBottomSheet(
            onDismissRequest = { showPrivacySheet = false },
            containerColor = palette.surface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 22.dp).padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Privacy & Permission Audit", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Lux Files declares no INTERNET permission. Your files, checksums, and indexes stay strictly on this device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkSecondary
                )
                PrivacyStatusRow("Network access", "Blocked (no permission)", true)
                PrivacyStatusRow("All Files Access", if (hasAllFilesAccess) "Granted" else "Not granted", hasAllFilesAccess)
                PrivacyStatusRow("Media Library", if (hasImages) "Granted" else "Limited / Not granted", hasImages)
                PrivacyStatusRow("Notifications", if (hasNotif) "Granted" else "Not granted", hasNotif)
                Spacer(modifier = Modifier.height(6.dp))
                Button(
                    shape = CircleShape,
                    onClick = { showPrivacySheet = false },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Done") }
            }
        }
    }

    if (showLicensesDialog) {
        AlertDialog(
            onDismissRequest = { showLicensesDialog = false },
            containerColor = palette.surface,
            title = { Text("Open Source Components") },
            text = {
                Text(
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
private fun PrivacyStatusRow(label: String, status: String, ok: Boolean) {
    val palette = LuxTheme.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.surfaceMuted)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(label, style = MaterialTheme.typography.titleSmall, color = palette.inkPrimary)
            Text(status, style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary)
        }
        Icon(
            Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = if (ok) palette.success else palette.inkTertiary,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun GroupTitle(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
        color = LuxTheme.palette.inkSecondary,
        modifier = Modifier.padding(start = 10.dp, bottom = 8.dp)
    )
}

@Composable
private fun IconBadge(icon: ImageVector, tint: Color) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(tint.copy(alpha = 0.11f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun RowHairline() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 62.dp, end = 16.dp),
        thickness = 0.55.dp,
        color = LuxTheme.palette.hairline
    )
}

@Composable
private fun SettingSwitchRow(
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
        IconBadge(icon, tint)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium), color = LuxTheme.palette.inkPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = LuxTheme.palette.inkSecondary)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingLinkRow(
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
        IconBadge(icon, tint)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium), color = LuxTheme.palette.inkPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = LuxTheme.palette.inkSecondary)
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = LuxTheme.palette.inkTertiary, modifier = Modifier.size(18.dp))
    }
}
