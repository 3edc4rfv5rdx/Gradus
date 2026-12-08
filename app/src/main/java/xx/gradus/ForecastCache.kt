package xx.gradus

import android.content.Context
import java.io.File

/**
 * The last forecast fetched for each selection, as the service sent it, so the
 * app opens on it at once and still has something to show without a network;
 * the sea temperature beside it in a file of its own, as it comes from another
 * request. One file per selection key and kind: the first line is when it was
 * fetched, the rest the response.
 */
object ForecastCache {
    private const val DIR = "forecasts"
    private const val SEA_SUFFIX = "_sea"

    data class Entry(val json: String, val fetchedAt: Long)

    fun load(context: Context, key: String): Entry? = load(file(context, key))

    fun save(context: Context, key: String, entry: Entry) = save(file(context, key), entry)

    fun loadSea(context: Context, key: String): Entry? = load(seaFile(context, key))

    fun saveSea(context: Context, key: String, entry: Entry) = save(seaFile(context, key), entry)

    /** Both the forecast and the sea temperature. */
    fun delete(context: Context, key: String) {
        file(context, key).delete()
        seaFile(context, key).delete()
    }

    private fun load(file: File): Entry? {
        if (!file.exists()) return null
        val text = runCatching { file.readText() }.getOrNull() ?: return null
        val newline = text.indexOf('\n')
        if (newline <= 0) return null
        val fetchedAt = text.substring(0, newline).toLongOrNull() ?: return null
        return Entry(text.substring(newline + 1), fetchedAt)
    }

    /**
     * Written beside and renamed over, so a crash mid-write leaves the old copy
     * whole; the copy beside under a name of its own, so the app and the
     * background fetch saving at once cannot write into one another's.
     */
    private fun save(file: File, entry: Entry) {
        val dir = file.parentFile ?: return
        dir.mkdirs()
        val temp = File.createTempFile(file.name, ".tmp", dir)
        temp.writeText("${entry.fetchedAt}\n${entry.json}")
        if (!temp.renameTo(file)) {
            temp.delete()
        }
    }

    /** "46.4825,30.7233" -> "46_4825_30_7233": a key as a file name. */
    private fun file(context: Context, key: String) =
        File(File(context.filesDir, DIR), key.replace(Regex("[^A-Za-z0-9-]"), "_"))

    /** Beside the forecast's file. Keys are "gps" or coordinates, so no forecast's file is named so. */
    private fun seaFile(context: Context, key: String) = File(file(context, key).path + SEA_SUFFIX)
}
