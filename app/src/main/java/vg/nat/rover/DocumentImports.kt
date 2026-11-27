package vg.nat.rover

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal suspend fun importImageDocument(context: Context, uri: Uri, assets: AssetStore): String = withContext(Dispatchers.IO) {
    val resolver = context.contentResolver
    val name = if (uri.scheme == "file") uri.lastPathSegment else resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
    }
    val extension = when (name?.substringAfterLast('.', "")?.lowercase(Locale.ROOT)) {
        "png" -> "png"
        "jpg", "jpeg" -> "jpg"
        "webp" -> "webp"
        else -> when (resolver.getType(uri)) {
            "image/png" -> "png"
            "image/jpeg" -> "jpg"
            "image/webp" -> "webp"
            else -> throw IOException("Choose a PNG, JPEG, or WebP image")
        }
    }
    assets.importImage(resolver.openInputStream(uri) ?: throw IOException("Unable to read image"), extension)
}
