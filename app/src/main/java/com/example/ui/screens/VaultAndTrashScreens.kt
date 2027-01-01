package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.SafeVaultItemEntity
import com.example.data.local.TrashItemEntity
import com.example.data.model.VaultLockType
import com.example.ui.components.FocusedGlassDialog
import com.example.ui.components.GlassBackHeader
import com.example.ui.components.GlassCard
import com.example.ui.components.VaultBiometricStatus
import com.example.ui.components.VaultFingerprintButton
import com.example.ui.components.VaultLockModeSwitcher
import com.example.ui.components.VaultPatternPad
import com.example.ui.components.VaultPinPad
import com.example.ui.components.VaultSecuritySettingsDialog
import com.example.ui.theme.CatAmber
import com.example.ui.theme.CatEmerald
import com.example.ui.theme.CatRed
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.gsapReveal
import com.example.ui.theme.gsapScrollReveal
import com.example.util.formatFileSize
import com.example.util.formatTimestamp

@Composable
fun SafeFolderScreen(
    isPinConfigured: Boolean,
    isPatternConfigured: Boolean,
    activeLockType: VaultLockType,
    isBiometricEnabled: Boolean,
    biometricStatus: VaultBiometricStatus,
    isUnlocked: Boolean,
    vaultItems: List<SafeVaultItemEntity>,
    onBack: () -> Unit,
    onSetupPin: (String) -> Unit,
    onVerifyPin: (String, (Boolean) -> Unit) -> Unit,
    onSetupPattern: (String) -> Unit,
    onVerifyPattern: (String, (Boolean) -> Unit) -> Unit,
    onSelectLockType: (VaultLockType) -> Unit,
    onToggleBiometric: (Boolean) -> Unit,
    onVerifyBiometricForEnable: (onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit,
    onOpenBiometricSettings: () -> Unit,
    onTriggerBiometric: (onError: (String) -> Unit) -> Unit,
    onResetSecurity: () -> Unit,
    onRestoreItem: (SafeVaultItemEntity) -> Unit,
    onDeleteItem: (SafeVaultItemEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val isBiometricAvailable = biometricStatus == VaultBiometricStatus.READY
    val isAnyLockConfigured = isPinConfigured || isPatternConfigured
    var configuringMode by remember { mutableStateOf<VaultLockType?>(null) }

    BackHandler(onBack = {
        if (configuringMode != null) {
            configuringMode = null
        } else {
            onBack()
        }
    })

    val tokens = LocalGlassTokens.current
    var selectedMode by remember(activeLockType, isPinConfigured, isPatternConfigured) {
        mutableStateOf(
            when {
                !isAnyLockConfigured -> activeLockType
                activeLockType == VaultLockType.PATTERN && isPatternConfigured -> VaultLockType.PATTERN
                isPinConfigured -> VaultLockType.PIN
                else -> VaultLockType.PATTERN
            }
        )
    }

    var pinInput by remember { mutableStateOf("") }
    var confirmStagePin by remember { mutableStateOf<String?>(null) }
    var confirmStagePattern by remember { mutableStateOf<String?>(null) }
    var patternError by remember { mutableStateOf(false) }
    var patternSuccess by remember { mutableStateOf(false) }
    var patternResetTrigger by remember { mutableIntStateOf(0) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var biometricDialogError by remember { mutableStateOf<String?>(null) }
    var showSecurityDialog by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    var didAutoPromptBiometric by remember { mutableStateOf(false) }

    // Automatically prompt fingerprint once when opening a locked Folder Aman
    LaunchedEffect(isUnlocked, isAnyLockConfigured, isBiometricEnabled, isBiometricAvailable) {
        if (!isUnlocked && isAnyLockConfigured && isBiometricEnabled && isBiometricAvailable && !didAutoPromptBiometric) {
            didAutoPromptBiometric = true
            onTriggerBiometric { msg -> errorMsg = msg }
        } else if (isUnlocked) {
            didAutoPromptBiometric = false
        }
    }

    val effectiveMode = configuringMode ?: selectedMode
    val isSetupFlow = !isAnyLockConfigured || configuringMode != null
    val canSwitchOnLockScreen = !isAnyLockConfigured || (isPinConfigured && isPatternConfigured)

    fun resetInputState() {
        pinInput = ""
        confirmStagePin = null
        confirmStagePattern = null
        patternError = false
        patternSuccess = false
        patternResetTrigger++
        errorMsg = null
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.fillMaxSize().widthIn(max = 640.dp)) {
            GlassBackHeader(
                title = "Folder Aman",
                onBack = {
                    if (configuringMode != null) {
                        resetInputState()
                        configuringMode = null
                    } else {
                        onBack()
                    }
                },
                trailing = {
                    if (isUnlocked && configuringMode == null) {
                        IconButton(
                            onClick = { showSecurityDialog = true },
                            modifier = Modifier.testTag("vault_security_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Security,
                                contentDescription = "Keamanan Folder Aman",
                                tint = tokens.accent
                            )
                        }
                    } else if (isAnyLockConfigured && configuringMode == null) {
                        TextButton(onClick = { showResetDialog = true }) {
                            Text("Reset", color = tokens.accent, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            )

            if (!isUnlocked || configuringMode != null) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .gsapReveal(index = 0)
                            .clip(RoundedCornerShape(20.dp))
                            .background(CatAmber.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = CatAmber,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = when {
                            isSetupFlow && effectiveMode == VaultLockType.PIN && confirmStagePin == null ->
                                "Buat PIN Folder Aman (4 digit)"
                            isSetupFlow && effectiveMode == VaultLockType.PIN ->
                                "Ulangi PIN untuk konfirmasi"
                            isSetupFlow && effectiveMode == VaultLockType.PATTERN && confirmStagePattern == null ->
                                "Buat Pola Folder Aman (min. 4 titik)"
                            isSetupFlow && effectiveMode == VaultLockType.PATTERN ->
                                "Ulangi Pola untuk konfirmasi"
                            effectiveMode == VaultLockType.PATTERN ->
                                "Gambar Pola Folder Aman"
                            else ->
                                "Masukkan PIN Folder Aman"
                        },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = tokens.textPrimary,
                        textAlign = TextAlign.Center
                    )

                    if (configuringMode == null && canSwitchOnLockScreen) {
                        Spacer(Modifier.height(14.dp))
                        VaultLockModeSwitcher(
                            selectedMode = selectedMode,
                            onSelectMode = { mode ->
                                if (mode != selectedMode) {
                                    resetInputState()
                                    selectedMode = mode
                                }
                            }
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    if (errorMsg != null) {
                        Text(
                            text = errorMsg!!,
                            color = CatRed,
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center
                        )
                    } else {
                        Spacer(Modifier.height(16.dp))
                    }
                    Spacer(Modifier.height(8.dp))

                    if (effectiveMode == VaultLockType.PIN) {
                        VaultPinPad(
                            pinInput = pinInput,
                            onDigitClick = { key ->
                                if (pinInput.length < 4) {
                                    errorMsg = null
                                    val next = pinInput + key
                                    pinInput = next
                                    if (next.length == 4) {
                                        if (isSetupFlow) {
                                            if (confirmStagePin == null) {
                                                confirmStagePin = next
                                                pinInput = ""
                                            } else if (confirmStagePin == next) {
                                                pinInput = ""
                                                confirmStagePin = null
                                                configuringMode = null
                                                onSetupPin(next)
                                            } else {
                                                errorMsg = "PIN tidak cocok. Coba lagi."
                                                confirmStagePin = null
                                                pinInput = ""
                                            }
                                        } else {
                                            onVerifyPin(next) { ok ->
                                                if (!ok) {
                                                    errorMsg = "PIN salah. Coba lagi."
                                                    pinInput = ""
                                                }
                                            }
                                        }
                                    }
                                }
                            },
                            onDeleteClick = {
                                if (pinInput.isNotEmpty()) pinInput = pinInput.dropLast(1)
                                errorMsg = null
                            }
                        )
                    } else {
                        VaultPatternPad(
                            isError = patternError,
                            isSuccess = patternSuccess,
                            resetTrigger = patternResetTrigger,
                            onInteractionStart = {
                                errorMsg = null
                                patternError = false
                                patternSuccess = false
                            },
                            onPatternComplete = { encoded ->
                                val dotCount = encoded.split("-").size
                                if (isSetupFlow) {
                                    if (dotCount < 4) {
                                        patternError = true
                                        errorMsg = "Minimal 4 titik. Coba lagi."
                                    } else if (confirmStagePattern == null) {
                                        confirmStagePattern = encoded
                                        patternSuccess = true
                                        patternResetTrigger++
                                    } else if (confirmStagePattern == encoded) {
                                        patternSuccess = true
                                        confirmStagePattern = null
                                        configuringMode = null
                                        onSetupPattern(encoded)
                                    } else {
                                        patternError = true
                                        errorMsg = "Pola tidak cocok. Coba lagi."
                                        confirmStagePattern = null
                                    }
                                } else {
                                    if (dotCount < 4) {
                                        patternError = true
                                        errorMsg = "Pola minimal 4 titik."
                                    } else {
                                        onVerifyPattern(encoded) { ok ->
                                            if (ok) {
                                                patternSuccess = true
                                            } else {
                                                patternError = true
                                                errorMsg = "Pola salah. Coba lagi."
                                            }
                                        }
                                    }
                                }
                            }
                        )
                    }

                    if (!isSetupFlow && isBiometricEnabled && isBiometricAvailable) {
                        Spacer(Modifier.height(18.dp))
                        VaultFingerprintButton(
                            onClick = {
                                errorMsg = null
                                onTriggerBiometric { msg -> errorMsg = msg }
                            }
                        )
                    }
                }
            } else {
                // Quick hint banner when fingerprint is available on device but not yet enabled
                if (isBiometricAvailable && !isBiometricEnabled) {
                    GlassCard(
                        shape = RoundedCornerShape(18.dp),
                        contentPadding = 12.dp,
                        onClick = { showSecurityDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 6.dp)
                            .gsapReveal(index = 0)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Fingerprint,
                                contentDescription = null,
                                tint = tokens.accent,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = "Aktifkan Sidik Jari atau Pola di pengaturan Keamanan",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = tokens.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                if (vaultItems.isEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(32.dp).gsapReveal(index = 0),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = CatAmber,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Folder Aman masih kosong.",
                            style = MaterialTheme.typography.titleMedium,
                            color = tokens.textPrimary
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Pilih file dari tab File lalu tekan menu titik tiga → 'Pindahkan ke Folder Aman' untuk menyembunyikannya dari Galeri.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        itemsIndexed(vaultItems, key = { _, it -> it.id }) { idx, item ->
                            GlassCard(
                                shape = RoundedCornerShape(20.dp),
                                contentPadding = 12.dp,
                                modifier = Modifier.fillMaxWidth().gsapScrollReveal(index = idx)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(CatAmber.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Rounded.InsertDriveFile,
                                            contentDescription = null,
                                            tint = CatAmber
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            item.displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = tokens.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "${formatFileSize(item.sizeBytes)} · ${formatTimestamp(item.addedAt)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = tokens.textSecondary
                                        )
                                    }
                                    IconButton(onClick = { onRestoreItem(item) }) {
                                        Icon(
                                            Icons.Rounded.Restore,
                                            contentDescription = "Keluarkan",
                                            tint = CatEmerald
                                        )
                                    }
                                    IconButton(onClick = { onDeleteItem(item) }) {
                                        Icon(
                                            Icons.Rounded.DeleteForever,
                                            contentDescription = "Hapus",
                                            tint = CatRed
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

    if (showSecurityDialog) {
        VaultSecuritySettingsDialog(
            activeLockType = activeLockType,
            isPinConfigured = isPinConfigured,
            isPatternConfigured = isPatternConfigured,
            isBiometricEnabled = isBiometricEnabled,
            biometricStatus = biometricStatus,
            biometricError = biometricDialogError,
            onSelectLockType = { type ->
                onSelectLockType(type)
                selectedMode = type
            },
            onConfigurePin = {
                showSecurityDialog = false
                biometricDialogError = null
                resetInputState()
                configuringMode = VaultLockType.PIN
            },
            onConfigurePattern = {
                showSecurityDialog = false
                biometricDialogError = null
                resetInputState()
                configuringMode = VaultLockType.PATTERN
            },
            onToggleBiometric = { enable ->
                biometricDialogError = null
                if (enable) {
                    onVerifyBiometricForEnable(
                        {
                            biometricDialogError = null
                            onToggleBiometric(true)
                        },
                        { err -> biometricDialogError = err }
                    )
                } else {
                    onToggleBiometric(false)
                }
            },
            onOpenBiometricSettings = onOpenBiometricSettings,
            onRequestReset = {
                showSecurityDialog = false
                biometricDialogError = null
                showResetDialog = true
            },
            onDismiss = {
                showSecurityDialog = false
                biometricDialogError = null
            }
        )
    }

    if (showResetDialog) {
        FocusedGlassDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Reset Kunci Folder Aman?") },
            content = {
                Text("PIN, Pola, dan sidik jari Folder Aman akan dihapus sehingga Anda dapat membuat kunci baru.")
            },
            confirmButton = {
                TextButton(onClick = {
                    showResetDialog = false
                    resetInputState()
                    configuringMode = null
                    didAutoPromptBiometric = false
                    onResetSecurity()
                }) { Text("Reset", color = CatRed) }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) { Text("Batal") }
            }
        )
    }
}

@Composable
fun TrashScreen(
    trashItems: List<TrashItemEntity>,
    onBack: () -> Unit,
    onRestore: (TrashItemEntity) -> Unit,
    onDeletePermanently: (TrashItemEntity) -> Unit,
    onEmptyTrash: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val tokens = LocalGlassTokens.current
    var showEmptyConfirm by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.fillMaxSize().widthIn(max = 640.dp)) {
            GlassBackHeader(
                title = "Sampah",
                onBack = onBack,
                trailing = {
                    if (trashItems.isNotEmpty()) {
                        Button(
                            onClick = { showEmptyConfirm = true },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = CatRed),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("empty_trash_button")
                        ) {
                            Text("Kosongkan", style = MaterialTheme.typography.labelMedium, color = Color.White)
                        }
                    }
                }
            )
            if (trashItems.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(32.dp).gsapReveal(index = 0),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = CatRed.copy(alpha = 0.7f), modifier = Modifier.size(52.dp))
                    Spacer(Modifier.height(10.dp))
                    Text("Sampah kosong.", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "File yang Anda hapus akan disimpan sementara di sini sebelum dihapus permanen.",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    itemsIndexed(trashItems, key = { _, it -> it.id }) { idx, item ->
                        GlassCard(
                            shape = RoundedCornerShape(20.dp),
                            contentPadding = 12.dp,
                            modifier = Modifier.fillMaxWidth().gsapScrollReveal(index = idx)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(CatRed.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = CatRed)
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.originalName, style = MaterialTheme.typography.titleSmall, color = tokens.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${formatFileSize(item.sizeBytes)} · ${formatTimestamp(item.deletedAt)}", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                                }
                                IconButton(onClick = { onRestore(item) }) {
                                    Icon(Icons.Rounded.Restore, contentDescription = "Pulihkan", tint = CatEmerald)
                                }
                                IconButton(onClick = { onDeletePermanently(item) }) {
                                    Icon(Icons.Rounded.DeleteForever, contentDescription = "Hapus permanen", tint = CatRed)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEmptyConfirm) {
        com.example.ui.components.FocusedGlassDialog(
            onDismissRequest = { showEmptyConfirm = false },
            title = { Text("Kosongkan Sampah?") },
            content = { Text("Semua ${trashItems.size} item akan dihapus permanen dan tidak dapat dipulihkan.") },
            confirmButton = {
                TextButton(onClick = {
                    showEmptyConfirm = false
                    onEmptyTrash()
                }) { Text("Hapus Semua", color = CatRed) }
            },
            dismissButton = {
                TextButton(onClick = { showEmptyConfirm = false }) { Text("Batal") }
            }
        )
    }
}
