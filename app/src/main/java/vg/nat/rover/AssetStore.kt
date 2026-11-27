package vg.nat.rover

import android.graphics.Typeface
import android.graphics.BitmapFactory
import androidx.compose.ui.text.font.FontFamily
import java.io.File
import java.io.InputStream
import java.util.UUID

internal class AssetStore(private val root: File) {
    fun stagingDirectory(): File {
        if (!root.isDirectory && !root.mkdirs()) throw java.io.IOException("Unable to create asset directory")
        return java.nio.file.Files.createTempDirectory(root.toPath(), "restore-").toFile()
    }

    fun resolve(relative: String): File? {
        if (File(relative).isAbsolute) return null
        val base = root.canonicalFile
        val target = File(base, relative).canonicalFile
        return target.takeIf { it.path.startsWith(base.path + File.separator) }
    }

    fun import(input: InputStream, directory: String, extension: String): String {
        require(directory in setOf("fonts", "images"))
        require(extension in setOf("ttf", "otf", "png", "jpg", "webp"))
        val relative = "$directory/${UUID.randomUUID()}.$extension"
        val target = requireNotNull(resolve(relative))
        if (!target.parentFile.isDirectory && !target.parentFile.mkdirs()) throw java.io.IOException("Unable to create asset directory")
        try {
            input.use { source -> target.outputStream().use { source.copyTo(it) } }
        } catch (error: Exception) {
            target.delete()
            throw error
        }
        return relative
    }

    fun importImage(input: InputStream, extension: String): String {
        val relative = import(input, "images", extension)
        val file = requireNotNull(resolve(relative))
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, options)
        if (options.outWidth <= 0 || options.outHeight <= 0) {
            file.delete()
            throw java.io.IOException("That image file could not be read")
        }
        return relative
    }

    fun isValidImage(relative: String?): Boolean {
        val file = relative?.let(::resolve)?.takeIf { it.isFile } ?: return false
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        return bounds.outWidth > 0 && bounds.outHeight > 0
    }

    fun loadFont(relative: String?): FontFamily? {
        if (relative == null) return null
        val file = resolve(relative) ?: return null
        return runCatching { FontFamily(Typeface.createFromFile(file)) }.getOrNull()
    }
}
