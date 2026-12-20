package dev.diskvisualizer.ui

import dev.diskvisualizer.R

import androidx.annotation.StringRes

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.ui.graphics.vector.ImageVector
import dev.diskvisualizer.model.Node

private val IMAGE = setOf("jpg", "jpeg", "png", "gif", "webp", "heic", "heif", "bmp", "dng", "raw", "svg", "avif")
private val VIDEO = setOf("mp4", "mkv", "mov", "avi", "webm", "3gp", "m4v", "ts", "wmv")
private val AUDIO = setOf("mp3", "m4a", "aac", "flac", "wav", "ogg", "opus", "amr", "mid", "wma")
private val ARCHIVE = setOf("zip", "rar", "7z", "tar", "gz", "xz", "bz2", "zst", "tgz", "img", "iso")
private val APP = setOf("apk", "apks", "xapk", "apkm", "obb", "aab", "so", "dex", "odex", "vdex", "oat")
private val DOC = setOf("pdf", "doc", "docx", "txt", "md", "odt", "xls", "xlsx", "ppt", "pptx", "csv", "epub", "rtf", "log")
private val CODE = setOf("json", "xml", "html", "js", "kt", "java", "py", "sh", "db", "sqlite", "yml", "yaml", "css")

fun iconFor(node: Node): ImageVector = when {
    node.isVirtual -> Icons.Filled.Android
    node.isDirectory -> Icons.Filled.Folder
    else -> iconForExtension(node.extension)
}

fun iconForExtension(ext: String): ImageVector = when (ext) {
    in IMAGE -> Icons.Filled.Image
    in VIDEO -> Icons.Filled.Movie
    in AUDIO -> Icons.Filled.MusicNote
    in ARCHIVE -> Icons.Filled.Archive
    in APP, Node.APP_STORAGE -> Icons.Filled.Android
    in DOC -> Icons.Filled.Description
    in CODE -> Icons.Filled.Code
    else -> Icons.AutoMirrored.Filled.InsertDriveFile
}

@StringRes
fun describeExtension(ext: String): Int = when (ext) {
    "" -> R.string.type_no_extension
    Node.APP_STORAGE -> R.string.type_app_storage
    in IMAGE -> R.string.type_image
    in VIDEO -> R.string.type_video
    in AUDIO -> R.string.type_audio
    in ARCHIVE -> R.string.type_archive
    in APP -> R.string.type_app_binary
    in DOC -> R.string.type_document
    in CODE -> R.string.type_data_code
    else -> R.string.type_file
}
