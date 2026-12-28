package com.example.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.log10
import kotlin.math.pow

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    val digitGroups = (log10(bytes.toDouble()) / log10(1024.0)).toInt().coerceIn(0, units.lastIndex)
    val value = bytes / 1024.0.pow(digitGroups.toDouble())
    return if (digitGroups == 0) {
        String.format(Locale.getDefault(), "%d %s", bytes, units[0])
    } else {
        String.format(Locale.getDefault(), "%.1f %s", value, units[digitGroups])
    }
}

fun formatStorageGb(bytes: Long): String {
    val gb = bytes / (1024.0 * 1024.0 * 1024.0)
    return String.format(Locale.getDefault(), "%.1f GB", gb)
}

fun formatTimestamp(millis: Long): String {
    if (millis <= 0L) return "-"
    val formatter = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID"))
    return formatter.format(Date(millis))
}

fun formatShortDate(millis: Long): String {
    if (millis <= 0L) return "-"
    val formatter = SimpleDateFormat("dd MMM yyyy", Locale("id", "ID"))
    return formatter.format(Date(millis))
}

fun formatDayMonth(millis: Long): String {
    if (millis <= 0L) return "Media"
    val formatter = SimpleDateFormat("d MMMM", Locale("id", "ID"))
    return formatter.format(Date(millis))
}

fun formatHourMinute(millis: Long): String {
    if (millis <= 0L) return "--:--"
    val formatter = SimpleDateFormat("HH:mm", Locale("id", "ID"))
    return formatter.format(Date(millis))
}

fun formatDateGroupHeader(millis: Long): String {
    if (millis <= 0L) return "Tanggal tidak diketahui"
    val calNow = java.util.Calendar.getInstance()
    val calItem = java.util.Calendar.getInstance().apply { timeInMillis = millis }

    val sameYear = calNow.get(java.util.Calendar.YEAR) == calItem.get(java.util.Calendar.YEAR)
    val dayDiff = if (sameYear) {
        calNow.get(java.util.Calendar.DAY_OF_YEAR) - calItem.get(java.util.Calendar.DAY_OF_YEAR)
    } else {
        Int.MAX_VALUE
    }

    return when (dayDiff) {
        0 -> "Hari ini"
        1 -> "Kemarin"
        else -> {
            val pattern = if (sameYear) "dd MMM" else "dd MMM yyyy"
            SimpleDateFormat(pattern, Locale("id", "ID")).format(Date(millis))
        }
    }
}

fun guessMimeType(name: String): String {
    val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
    return when (ext) {
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        "bmp", "heic", "heif" -> "image/$ext"
        "mp4", "mkv", "avi", "mov", "webm", "3gp" -> "video/$ext"
        "mp3" -> "audio/mpeg"
        "wav", "ogg", "flac", "m4a", "aac" -> "audio/$ext"
        "pdf" -> "application/pdf"
        "doc" -> "application/msword"
        "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        "xls" -> "application/vnd.ms-excel"
        "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        "ppt" -> "application/vnd.ms-powerpoint"
        "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
        "txt", "md", "log", "csv", "json", "xml", "html", "css", "js", "kt", "java", "py", "ini", "yaml", "yml" -> "text/plain"
        "zip" -> "application/zip"
        "rar" -> "application/x-rar-compressed"
        "7z" -> "application/x-7z-compressed"
        "tar", "gz" -> "application/gzip"
        "apk", "xapk", "apks" -> "application/vnd.android.package-archive"
        else -> "application/octet-stream"
    }
}

fun isTextLikeFile(name: String, mimeType: String): Boolean {
    if (mimeType.startsWith("text/")) return true
    val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
    return ext in setOf("txt", "md", "json", "xml", "kt", "java", "py", "js", "ts", "html", "css", "log", "csv", "ini", "cfg", "yaml", "yml", "gradle", "properties", "sh")
}
