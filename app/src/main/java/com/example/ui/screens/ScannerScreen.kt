package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileCopy
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.FileEntry
import com.example.data.model.ScannerResult
import com.example.ui.components.GlassBackHeader
import com.example.ui.components.GlassCard
import com.example.ui.theme.CatAndroid
import com.example.ui.theme.CatPink
import com.example.ui.theme.CatPurple
import com.example.ui.theme.CatRed
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.gsapReveal
import com.example.ui.theme.gsapScrollReveal
import com.example.util.formatFileSize

@Composable
fun ScannerScreen(
    result: ScannerResult,
    hasAllFilesAccess: Boolean,
    onBack: () -> Unit,
    onRequestAllFilesAccess: () -> Unit,
    onRunScan: () -> Unit,
    onTrashFiles: (List<FileEntry>) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val tokens = LocalGlassTokens.current

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.fillMaxSize().widthIn(max = 680.dp)) {
            GlassBackHeader(title = "Pemindai Pintar", onBack = onBack)

            LazyColumn(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    GlassCard(
                        shape = RoundedCornerShape(24.dp),
                        contentPadding = 20.dp,
                        modifier = Modifier.fillMaxWidth().gsapReveal(index = 0)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(CatPink.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.CropFree, contentDescription = null, tint = CatPink, modifier = Modifier.size(34.dp))
                            }
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = when {
                                    result.isScanning -> "Sedang memindai penyimpanan..."
                                    result.hasScanned -> "${result.scannedFilesCount} file dipindai"
                                    else -> "Temukan File Besar & Duplikat"
                                },
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = tokens.textPrimary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (result.hasScanned) {
                                    "Potensi ruang dibebaskan: ${formatFileSize(result.totalReclaimableBytes)}"
                                } else {
                                    "Analisis file >50 MB, duplikat (hash SHA-256), dan file APK installer lama."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textSecondary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(16.dp))
                            if (!hasAllFilesAccess) {
                                Button(
                                    onClick = onRequestAllFilesAccess,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = tokens.accent)
                                ) {
                                    Text("Izinkan Akses Semua File")
                                }
                            } else if (result.isScanning) {
                                CircularProgressIndicator(color = CatPink)
                            } else {
                                Button(
                                    onClick = onRunScan,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = tokens.accent),
                                    modifier = Modifier.testTag("start_scan_button")
                                ) {
                                    Icon(Icons.Rounded.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (result.hasScanned) "Pindai Ulang" else "Mulai Pemindaian")
                                }
                            }
                            result.errorMessage?.let {
                                Spacer(Modifier.height(8.dp))
                                Text(it, color = CatRed, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                            }
                        }
                    }
                }

                if (result.hasScanned) {
                    // Duplicate groups
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp).gsapReveal(index = 1),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.FileCopy, contentDescription = null, tint = CatPurple, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("File Duplikat (${result.duplicateGroups.size} grup)", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                            }
                            if (result.duplicateFilesFlat.isNotEmpty()) {
                                Button(
                                    onClick = { onTrashFiles(result.duplicateFilesFlat) },
                                    colors = ButtonDefaults.buttonColors(containerColor = CatRed),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    Text("Bersihkan", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                    if (result.duplicateGroups.isEmpty()) {
                        item {
                            Text("Tidak ada file duplikat ditemukan.", color = tokens.textSecondary, style = MaterialTheme.typography.bodyMedium)
                        }
                    } else {
                        itemsIndexed(result.duplicateGroups, key = { _, it -> it.hash }) { idx, group ->
                            GlassCard(
                                shape = RoundedCornerShape(20.dp),
                                contentPadding = 14.dp,
                                modifier = Modifier.fillMaxWidth().gsapScrollReveal(index = idx)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "${group.files.size} salinan identik · Hemat ${formatFileSize(group.wastedBytes)}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = CatPurple
                                    )
                                    group.files.forEachIndexed { idx, file ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = if (idx == 0) "• [Simpan] ${file.name}" else "• ${file.name}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = tokens.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (idx > 0) {
                                                IconButton(onClick = { onTrashFiles(listOf(file)) }) {
                                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Buang duplikat", tint = CatRed, modifier = Modifier.size(18.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Large files
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp).gsapReveal(index = 1),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Storage, contentDescription = null, tint = CatPink, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("File Besar > 50 MB (${result.largeFiles.size})", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                        }
                    }
                    if (result.largeFiles.isEmpty()) {
                        item {
                            Text("Tidak ada file berukuran lebih dari 50 MB.", color = tokens.textSecondary, style = MaterialTheme.typography.bodyMedium)
                        }
                    } else {
                        itemsIndexed(result.largeFiles, key = { _, it -> it.id }) { idx, file ->
                            ScanFileRow(file, onTrash = { onTrashFiles(listOf(file)) }, modifier = Modifier.gsapScrollReveal(index = idx))
                        }
                    }

                    // Old APKs
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp).gsapReveal(index = 1),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Android, contentDescription = null, tint = CatAndroid, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("File APK Installer (${result.oldApks.size})", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                        }
                    }
                    if (result.oldApks.isEmpty()) {
                        item {
                            Text("Tidak ada file APK tersimpan.", color = tokens.textSecondary, style = MaterialTheme.typography.bodyMedium)
                        }
                    } else {
                        itemsIndexed(result.oldApks, key = { _, it -> "apk_${it.id}" }) { idx, file ->
                            ScanFileRow(file, onTrash = { onTrashFiles(listOf(file)) }, modifier = Modifier.gsapScrollReveal(index = idx))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScanFileRow(entry: FileEntry, onTrash: () -> Unit, modifier: Modifier = Modifier) {
    val tokens = LocalGlassTokens.current
    GlassCard(shape = RoundedCornerShape(18.dp), contentPadding = 12.dp, modifier = modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(entry.name, style = MaterialTheme.typography.titleSmall, color = tokens.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${formatFileSize(entry.sizeBytes)} · ${entry.path}", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = onTrash) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Pindahkan ke Sampah", tint = CatRed)
            }
        }
    }
}
