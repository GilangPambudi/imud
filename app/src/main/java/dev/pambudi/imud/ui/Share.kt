package dev.pambudi.imud.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import dev.pambudi.imud.data.IgUser
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val INSTAGRAM_PACKAGE = "com.instagram.android"
private const val EXPORT_MAX_AGE_MS = 24L * 60 * 60 * 1000

private fun profileUri(username: String): Uri = Uri.parse("https://www.instagram.com/$username/")

fun openProfile(context: Context, username: String) {
    val uri = profileUri(username)
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri).setPackage(INSTAGRAM_PACKAGE))
    } catch (e: ActivityNotFoundException) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
    }
}

fun exportCsv(context: Context, account: String, list: String, users: List<IgUser>): Uri {
    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
    val cutoff = System.currentTimeMillis() - EXPORT_MAX_AGE_MS
    dir.listFiles()?.filter { it.lastModified() < cutoff }?.forEach { it.delete() }
    val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
    val file = File(dir, "imud-$account-$list-$stamp.csv")
    file.bufferedWriter(Charsets.UTF_8).use { w ->
        w.write("username,full_name,verified,url\n")
        users.forEach { u ->
            w.write(listOf(u.username, u.fullName, u.verified.toString(), profileUri(u.username).toString()).joinToString(",") { csvField(it) })
            w.write("\n")
        }
    }
    return FileProvider.getUriForFile(context, "${context.packageName}.files", file)
}

private fun csvField(v: String): String =
    if (v.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + v.replace("\"", "\"\"") + "\"" else v

fun shareFile(context: Context, uri: Uri, mime: String) {
    val send = Intent(Intent.ACTION_SEND)
        .setType(mime)
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = ClipData.newRawUri("", uri)
    context.startActivity(Intent.createChooser(send, null))
}
