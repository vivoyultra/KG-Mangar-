package com.example.ui.screens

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AppFontStyle
import com.example.data.model.AppPreferences
import com.example.data.model.ServerStatus
import com.example.ui.components.GlassCard
import com.example.ui.theme.CatEmerald
import com.example.ui.theme.CatRed
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.fontFamilyFor

@Composable
fun SettingsScreen(
    preferences: AppPreferences,
    hasAllFilesAccess: Boolean,
    serverStatus: ServerStatus,
    onToggleDarkMode: (Boolean) -> Unit,
    onToggleHidden: (Boolean) -> Unit,
    onToggleGrid: (Boolean) -> Unit,
    onToggleGlassBlur: (Boolean) -> Unit,
    onToggleSlidingCapsule: (Boolean) -> Unit,
    onSelectFontStyle: (AppFontStyle) -> Unit,
    onRequestAllFilesAccess: () -> Unit,
    onOpenServerSheet: () -> Unit,
    onOpenSafeFolder: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGlassTokens.current
    var showFontDialog by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = tokens.textPrimary
                )
            }

            // Primary grouped Liquid Glass card matching Screenshot_20261226-201705
            item {
                GlassCard(
                    shape = RoundedCornerShape(24.dp),
                    contentPadding = 0.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        SettingsSwitchRow(
                            label = stringResource(R.string.settings_dark_mode),
                            checked = preferences.isDarkMode,
                            testTag = "setting_dark_mode",
                            onCheckedChange = onToggleDarkMode
                        )
                        GlassDivider()
                        SettingsSwitchRow(
                            label = stringResource(R.string.settings_hidden_files),
                            checked = preferences.showHiddenFiles,
                            testTag = "setting_hidden_files",
                            onCheckedChange = onToggleHidden
                        )
                        GlassDivider()
                        SettingsSwitchRow(
                            label = stringResource(R.string.settings_show_grid),
                            checked = preferences.isGridMode,
                            testTag = "setting_grid_mode",
                            onCheckedChange = onToggleGrid
                        )
                        GlassDivider()
                        SettingsSwitchRow(
                            label = stringResource(R.string.settings_glass_blur),
                            checked = preferences.enableGlassBlur,
                            testTag = "setting_glass_blur",
                            onCheckedChange = onToggleGlassBlur
                        )
                        GlassDivider()
                        SettingsSwitchRow(
                            label = stringResource(R.string.settings_sliding_capsule),
                            checked = preferences.enableSlidingCapsule,
                            testTag = "setting_sliding_capsule",
                            onCheckedChange = onToggleSlidingCapsule
                        )
                        GlassDivider()
                        SettingsValueRow(
                            label = stringResource(R.string.settings_font_style),
                            value = preferences.fontStyle.label,
                            testTag = "setting_font_style",
                            onClick = { showFontDialog = true }
                        )
                    }
                }
            }

            // Secondary utilities group
            item {
                GlassCard(
                    shape = RoundedCornerShape(24.dp),
                    contentPadding = 0.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        SettingsValueRow(
                            label = "Akses Penyimpanan",
                            value = if (hasAllFilesAccess) "Aktif" else "Belum diizinkan",
                            valueColor = if (hasAllFilesAccess) CatEmerald else tokens.accent,
                            testTag = "setting_storage_access",
                            onClick = onRequestAllFilesAccess
                        )
                        GlassDivider()
                        SettingsValueRow(
                            label = "Server Wi-Fi Lokal",
                            value = if (serverStatus.isRunning) serverStatus.shortAddress else "Mati",
                            valueColor = if (serverStatus.isRunning) CatEmerald else tokens.textSecondary,
                            testTag = "setting_wifi_server",
                            onClick = onOpenServerSheet
                        )
                        GlassDivider()
                        SettingsValueRow(
                            label = "PIN Folder Aman",
                            value = if (preferences.isPinConfigured) "Aktif" else "Atur PIN",
                            valueColor = if (preferences.isPinConfigured) CatEmerald else tokens.accent,
                            testTag = "setting_vault_pin",
                            onClick = onOpenSafeFolder
                        )
                    }
                }
            }
        }
    }

    if (showFontDialog) {
        AlertDialog(
            onDismissRequest = { showFontDialog = false },
            title = { Text(stringResource(R.string.settings_font_style)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    AppFontStyle.entries.forEach { style ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onSelectFontStyle(style)
                                    showFontDialog = false
                                }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = preferences.fontStyle == style,
                                onClick = {
                                    onSelectFontStyle(style)
                                    showFontDialog = false
                                }
                            )
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = style.label,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = fontFamilyFor(style)
                                    )
                                )
                                Text(
                                    text = style.subtitle,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = fontFamilyFor(style)
                                    ),
                                    color = LocalGlassTokens.current.textSecondary
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFontDialog = false }) { Text("Tutup") }
            }
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    label: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    val tokens = LocalGlassTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
            color = tokens.textPrimary
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = tokens.accent,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = if (tokens.isDark) Color(0xFF334155) else Color(0xFFD0D5E2),
                uncheckedBorderColor = Color.Transparent
            )
        )
    }
}

@Composable
private fun SettingsValueRow(
    label: String,
    value: String,
    testTag: String,
    onClick: () -> Unit,
    valueColor: Color? = null
) {
    val tokens = LocalGlassTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
            color = tokens.textPrimary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = valueColor ?: tokens.textPrimary
        )
    }
}

@Composable
fun GlassDivider() {
    HorizontalDivider(
        color = LocalGlassTokens.current.divider,
        thickness = 1.dp,
        modifier = Modifier.padding(horizontal = 16.dp)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WifiServerBottomSheet(
    status: ServerStatus,
    onToggleServer: () -> Unit,
    onCopiedMessage: () -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalGlassTokens.current
    val clipboard = LocalClipboardManager.current

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background((if (status.isRunning) CatEmerald else tokens.accent).copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (status.isRunning) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                    contentDescription = null,
                    tint = if (status.isRunning) CatEmerald else tokens.accent,
                    modifier = Modifier.size(34.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Server Berbagi File Wi-Fi",
                style = MaterialTheme.typography.titleLarge,
                color = tokens.textPrimary
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (status.isRunning) {
                    "Buka alamat di bawah melalui browser di HP atau laptop yang terhubung ke Wi-Fi yang sama."
                } else {
                    "Nyalakan server lokal untuk menjelajahi dan mengunduh file tanpa kabel."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.textSecondary
            )
            Spacer(Modifier.height(16.dp))
            GlassCard(
                shape = RoundedCornerShape(18.dp),
                contentPadding = 14.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (status.isRunning) "Alamat Aktif" else "Alamat Default",
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.textSecondary
                        )
                        Text(
                            text = status.displayUrl,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (status.isRunning) CatEmerald else tokens.textPrimary
                        )
                    }
                    TextButton(onClick = {
                        clipboard.setText(AnnotatedString(status.displayUrl))
                        onCopiedMessage()
                    }) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Salin", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Salin")
                    }
                }
            }
            status.errorMessage?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, color = CatRed, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = onToggleServer,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (status.isRunning) CatRed else tokens.accent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("toggle_wifi_server_button")
            ) {
                Text(
                    text = if (status.isRunning) "Hentikan Server" else "Nyalakan Server",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White
                )
            }
        }
    }
}
