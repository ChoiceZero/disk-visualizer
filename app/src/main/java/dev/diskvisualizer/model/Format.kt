package dev.diskvisualizer.model

import androidx.compose.runtime.Composable

import dev.diskvisualizer.R

import androidx.compose.ui.res.pluralStringResource

import java.util.Locale

private val UNITS = arrayOf("B", "KB", "MB", "GB", "TB", "PB")

/** Formats bytes with binary multiples, like WizTree-style tools ("1.5 GB" = 1.5 × 1024³ bytes). */
fun formatSize(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    var value = bytes.toDouble()
    var unit = 0
    while (value >= 1024 && unit < UNITS.lastIndex) {
        value /= 1024
        unit++
    }
    val pattern = when {
        value >= 100 -> "%.0f %s"
        value >= 10 -> "%.1f %s"
        else -> "%.2f %s"
    }
    return String.format(Locale.US, pattern, value, UNITS[unit])
}

fun formatPercent(part: Long, whole: Long): String {
    if (whole <= 0) return "0%"
    val p = part * 100.0 / whole
    return when {
        p >= 10 -> String.format(Locale.US, "%.0f%%", p)
        p >= 0.1 -> String.format(Locale.US, "%.1f%%", p)
        p > 0 -> "<0.1%"
        else -> "0%"
    }
}

fun formatCount(n: Int): String = String.format(Locale.getDefault(), "%,d", n)
fun formatCount(n: Long): String = String.format(Locale.getDefault(), "%,d", n)

@Composable
fun formatFiles(n: Int): String = pluralStringResource(R.plurals.files, n, formatCount(n))

@Composable
fun formatFolders(n: Int): String = pluralStringResource(R.plurals.folders, n, formatCount(n))
