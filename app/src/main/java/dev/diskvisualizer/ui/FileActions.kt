package dev.diskvisualizer.ui

import dev.diskvisualizer.R

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.core.content.FileProvider
import dev.diskvisualizer.model.Node
import java.io.File

private fun uriFor(context: Context, node: Node) =
    FileProvider.getUriForFile(context, "${context.packageName}.files", File(node.path))

private fun mimeOf(node: Node) =
    MimeTypeMap.getSingleton().getMimeTypeFromExtension(node.extension) ?: "application/octet-stream"

fun openFile(context: Context, node: Node) {
    val intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(uriFor(context, node), mimeOf(node))
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    launch(context, Intent.createChooser(intent, context.getString(R.string.open_chooser, node.name)))
}

fun shareFile(context: Context, node: Node) {
    val intent = Intent(Intent.ACTION_SEND)
        .setType(mimeOf(node))
        .putExtra(Intent.EXTRA_STREAM, uriFor(context, node))
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    launch(context, Intent.createChooser(intent, context.getString(R.string.share_chooser, node.name)))
}

fun copyPath(context: Context, node: Node) {
    val cm = context.getSystemService(ClipboardManager::class.java)
    cm.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.clip_label), node.path))
    Toast.makeText(context, R.string.path_copied, Toast.LENGTH_SHORT).show()
}

/** Opens the system settings page of an installed app, where its cache and data can be cleared. */
fun openAppInfo(context: Context, packageName: String) {
    launch(context, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
}

private fun launch(context: Context, intent: Intent) {
    try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, R.string.no_app_to_open, Toast.LENGTH_SHORT).show()
    } catch (_: IllegalArgumentException) {
        Toast.makeText(context, R.string.cannot_share, Toast.LENGTH_SHORT).show()
    }
}
