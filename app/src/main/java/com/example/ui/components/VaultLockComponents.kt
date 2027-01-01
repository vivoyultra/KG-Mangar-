package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.VaultLockType
import com.example.ui.theme.CatEmerald
import com.example.ui.theme.CatRed
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.gsapReveal

@Composable
fun VaultLockModeSwitcher(
    selectedMode: VaultLockType,
    onSelectMode: (VaultLockType) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGlassTokens.current
    val outerShape = RoundedCornerShape(18.dp)

    Row(
        modifier = modifier
            .clip(outerShape)
            .background(tokens.cardSurface)
            .border(1.dp, tokens.cardBorderBrush, outerShape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        VaultLockType.entries.forEach { mode ->
            val isSelected = mode == selectedMode
            val chipShape = RoundedCornerShape(14.dp)
            Row(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(chipShape)
                    .background(if (isSelected) tokens.accent else Color.Transparent)
                    .testTag("vault_mode_${mode.key}")
                    .clickable { onSelectMode(mode) }
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = if (mode == VaultLockType.PIN) Icons.Rounded.Pin else Icons.Rounded.GridOn,
                    contentDescription = null,
                    tint = if (isSelected) Color.White else tokens.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = mode.label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (isSelected) Color.White else tokens.textSecondary
                )
            }
        }
    }
}

@Composable
fun VaultPinPad(
    pinInput: String,
    onDigitClick: (String) -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGlassTokens.current

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // PIN indicator dots
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            repeat(4) { idx ->
                val filled = idx < pinInput.length
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(if (filled) tokens.accent else tokens.textSecondary.copy(alpha = 0.25f))
                        .border(1.dp, tokens.cardBorderTop, CircleShape)
                )
            }
        }
        Spacer(Modifier.height(22.dp))

        val rows = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf("", "0", "DEL")
        )
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            rows.forEachIndexed { rowIdx, row ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    modifier = Modifier.gsapReveal(index = rowIdx + 1, slideYDp = 16.dp)
                ) {
                    row.forEach { key ->
                        when (key) {
                            "" -> Spacer(Modifier.size(68.dp))
                            "DEL" -> Box(
                                modifier = Modifier
                                    .size(68.dp)
                                    .clip(CircleShape)
                                    .testTag("pin_key_del")
                                    .clickable(onClick = onDeleteClick),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.Backspace,
                                    contentDescription = "Hapus",
                                    tint = tokens.textPrimary
                                )
                            }
                            else -> GlassCard(
                                shape = CircleShape,
                                contentPadding = 0.dp,
                                onClick = { onDigitClick(key) },
                                modifier = Modifier
                                    .size(68.dp)
                                    .testTag("pin_key_$key")
                            ) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text(
                                        text = key,
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = tokens.textPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VaultFingerprintButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGlassTokens.current
    val shape = RoundedCornerShape(22.dp)
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(tokens.accent.copy(alpha = if (tokens.isDark) 0.22f else 0.12f))
            .border(1.dp, tokens.accent.copy(alpha = 0.45f), shape)
            .testTag("vault_fingerprint_button")
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Fingerprint,
            contentDescription = "Buka dengan sidik jari",
            tint = tokens.accent,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = "Gunakan Sidik Jari",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = tokens.accent
        )
    }
}

@Composable
fun VaultSecuritySettingsDialog(
    activeLockType: VaultLockType,
    isPinConfigured: Boolean,
    isPatternConfigured: Boolean,
    isBiometricEnabled: Boolean,
    biometricStatus: VaultBiometricStatus,
    biometricError: String?,
    onSelectLockType: (VaultLockType) -> Unit,
    onConfigurePin: () -> Unit,
    onConfigurePattern: () -> Unit,
    onToggleBiometric: (Boolean) -> Unit,
    onOpenBiometricSettings: () -> Unit,
    onRequestReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalGlassTokens.current
    val isBiometricReady = biometricStatus == VaultBiometricStatus.READY

    FocusedGlassDialog(
        onDismissRequest = onDismiss,
        title = { Text("Keamanan Folder Aman") },
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Fingerprint toggle row (supports in-display, side button, and rear sensors)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(tokens.cardSurface)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Fingerprint,
                            contentDescription = null,
                            tint = if (isBiometricReady) tokens.accent else tokens.textSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Sidik Jari",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = tokens.textPrimary
                            )
                            Text(
                                text = when (biometricStatus) {
                                    VaultBiometricStatus.READY ->
                                        "Mendukung sensor di layar, samping, & belakang"
                                    VaultBiometricStatus.NONE_ENROLLED ->
                                        "Sensor terdeteksi · Belum ada sidik jari terdaftar"
                                    VaultBiometricStatus.UNAVAILABLE ->
                                        "Sensor sedang sibuk / belum siap"
                                    VaultBiometricStatus.NO_HARDWARE ->
                                        "Perangkat tidak memiliki sensor sidik jari"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (biometricStatus == VaultBiometricStatus.NONE_ENROLLED) {
                            TextButton(
                                onClick = onOpenBiometricSettings,
                                modifier = Modifier.testTag("vault_enroll_biometric_button")
                            ) {
                                Text("Daftarkan", color = tokens.accent, style = MaterialTheme.typography.labelLarge)
                            }
                        } else {
                            Switch(
                                checked = isBiometricEnabled && isBiometricReady,
                                enabled = isBiometricReady,
                                onCheckedChange = onToggleBiometric,
                                colors = SwitchDefaults.colors(checkedTrackColor = tokens.accent),
                                modifier = Modifier.testTag("vault_biometric_switch")
                            )
                        }
                    }
                    if (!biometricError.isNullOrBlank()) {
                        Text(
                            text = biometricError,
                            style = MaterialTheme.typography.bodySmall,
                            color = CatRed
                        )
                    }
                }

                // PIN setup / select row
                SecurityMethodRow(
                    icon = Icons.Rounded.Pin,
                    title = if (isPinConfigured) "Ubah PIN" else "Atur PIN",
                    subtitle = when {
                        isPinConfigured && activeLockType == VaultLockType.PIN -> "Aktif sebagai kunci utama"
                        isPinConfigured -> "Tersimpan · Ketuk untuk ubah"
                        else -> "Belum diatur"
                    },
                    isActive = isPinConfigured && activeLockType == VaultLockType.PIN,
                    onClick = onConfigurePin,
                    actionLabel = if (isPinConfigured && activeLockType != VaultLockType.PIN) "Pakai" else null,
                    onActionClick = { onSelectLockType(VaultLockType.PIN) },
                    testTag = "vault_setup_pin_button"
                )

                // Pattern setup / select row
                SecurityMethodRow(
                    icon = Icons.Rounded.GridOn,
                    title = if (isPatternConfigured) "Ubah Pola" else "Atur Pola",
                    subtitle = when {
                        isPatternConfigured && activeLockType == VaultLockType.PATTERN -> "Aktif sebagai kunci utama"
                        isPatternConfigured -> "Tersimpan · Ketuk untuk ubah"
                        else -> "Belum diatur (minimal 4 titik)"
                    },
                    isActive = isPatternConfigured && activeLockType == VaultLockType.PATTERN,
                    onClick = onConfigurePattern,
                    actionLabel = if (isPatternConfigured && activeLockType != VaultLockType.PATTERN) "Pakai" else null,
                    onActionClick = { onSelectLockType(VaultLockType.PATTERN) },
                    testTag = "vault_setup_pattern_button"
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onRequestReset,
                modifier = Modifier.testTag("vault_reset_all_button")
            ) {
                Text("Reset Semua", color = CatRed)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup", color = tokens.accent)
            }
        }
    )
}

@Composable
private fun SecurityMethodRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    isActive: Boolean,
    onClick: () -> Unit,
    actionLabel: String?,
    onActionClick: () -> Unit,
    testTag: String
) {
    val tokens = LocalGlassTokens.current
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(shape)
            .background(tokens.cardSurface)
            .then(
                if (isActive) Modifier.border(1.dp, CatEmerald.copy(alpha = 0.5f), shape) else Modifier
            )
            .testTag(testTag)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isActive) CatEmerald else tokens.accent,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = tokens.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (isActive) CatEmerald else tokens.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (actionLabel != null) {
            TextButton(onClick = onActionClick) {
                Text(actionLabel, color = tokens.accent, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
