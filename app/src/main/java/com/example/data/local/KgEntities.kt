package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "trash_items")
data class TrashItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val originalName: String,
    val originalPath: String,
    val storedFileName: String,
    val sizeBytes: Long,
    val mimeType: String,
    val isDirectory: Boolean = false,
    val deletedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "safe_vault_items")
data class SafeVaultItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val displayName: String,
    val originalPath: String,
    val storedFileName: String,
    val sizeBytes: Long,
    val mimeType: String,
    val addedAt: Long = System.currentTimeMillis()
)
