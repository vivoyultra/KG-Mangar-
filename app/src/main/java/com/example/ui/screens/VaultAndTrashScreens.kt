package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.SafeVaultItemEntity
import com.example.data.local.TrashItemEntity
import com.example.ui.components.FocusedGlassDialog
import com.example.ui.components.GlassBackHeader
import com.example.ui.components.GlassCard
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
    isUnlocked: Boolean,
    vaultItems: List<SafeVaultItemEntity>,
    onBack: () -> Unit,
    onSetupPin: (String) -> Unit,
    onVerifyPin: (String, (Boolean) -> Unit) -> Unit,
    onResetPin: () -> Unit,
    onRestoreItem: (SafeVaultItemEntity) -> Unit,
    onDeleteItem: (SafeVaultItemEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val tokens = LocalGlassTokens.current
    var pinInput by remember { mutableStateOf("") }
    var confirmStagePin by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var showResetDialog by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.fillMaxSize().widthIn(max = 640.dp)) {
            GlassBackHeader(
                title = "Folder Aman",
                onBack = onBack,
                trailing = {
                    if (isPinConfigured) {
                        TextButton(onClick = { showResetDialog = true }) {
                            Text("Reset PIN", color = tokens.accent, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            )

            if (!isUnlocked) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 28.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .gsapReveal(index = 0)
                            .clip(RoundedCornerShape(22.dp))
                            .background(CatAmber.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = CatAmber, modifier = Modifier.size(34.dp))
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = when {
                            !isPinConfigured && confirmStagePin == null -> "Buat PIN Folder Aman (4 digit)"
                            !isPinConfigured && confirmStagePin != null -> "Ulangi PIN untuk konfirmasi"
                            else -> "Masukkan PIN Folder Aman"
                        },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = tokens.textPrimary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(18.dp))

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
                    if (errorMsg != null) {
                        Spacer(Modifier.height(12.dp))
                        Text(errorMsg!!, color = CatRed, style = MaterialTheme.typography.bodySmall)
                    } else {
                        Spacer(Modifier.height(28.dp))
                    }

                    // Numeric keypad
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
                                modifier = Modifier.gsapReveal(index = rowIdx + 1, slideYDp = 12.dp, staggerMs = 28L)
                            ) {
                                row.forEach { key ->
                                    when (key) {
                                        "" -> Spacer(Modifier.size(68.dp))
                                        "DEL" -> Box(
                                            modifier = Modifier
                                                .size(68.dp)
                                                .clip(CircleShape)
                                                .clickable {
                                                    if (pinInput.isNotEmpty()) pinInput = pinInput.dropLast(1)
                                                    errorMsg = null
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.AutoMirrored.Rounded.Backspace, contentDescription = "Hapus", tint = tokens.textPrimary)
                                        }
                                        else -> GlassCard(
                                            shape = CircleShape,
                                            contentPadding = 0.dp,
                                            onClick = {
                                                if (pinInput.length < 4) {
                                                    errorMsg = null
                                                    val next = pinInput + key
                                                    pinInput = next
                                                    if (next.length == 4) {
                                                        if (!isPinConfigured) {
                                                            if (confirmStagePin == null) {
                                                                confirmStagePin = next
                                                                pinInput = ""
                                                            } else if (confirmStagePin == next) {
                                                                pinInput = ""
                                                                confirmStagePin = null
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
                                            modifier = Modifier.size(68.dp).testTag("pin_key_$key")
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
            } else if (vaultItems.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(32.dp).gsapReveal(index = 0),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = CatAmber, modifier = Modifier.size(48.dp))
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
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(CatAmber.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.InsertDriveFile, contentDescription = null, tint = CatAmber)
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.displayName, style = MaterialTheme.typography.titleSmall, color = tokens.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${formatFileSize(item.sizeBytes)} · ${formatTimestamp(item.addedAt)}", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                                }
                                IconButton(onClick = { onRestoreItem(item) }) {
                                    Icon(Icons.Rounded.Restore, contentDescription = "Keluarkan", tint = CatEmerald)
                                }
                                IconButton(onClick = { onDeleteItem(item) }) {
                                    Icon(Icons.Rounded.DeleteForever, contentDescription = "Hapus", tint = CatRed)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showResetDialog) {
        com.example.ui.components.FocusedGlassDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Reset PIN Folder Aman?") },
            content = { Text("PIN lama akan dihapus sehingga Anda dapat membuat PIN baru saat membuka Folder Aman.") },
            confirmButton = {
                TextButton(onClick = {
                    showResetDialog = false
                    pinInput = ""
                    confirmStagePin = null
                    onResetPin()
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
