package com.richard.survival.data

import android.content.Context
import android.util.Log
import com.richard.survival.native.NativeLib
import java.io.File

/**
 * bge-small-en-v1.5 embedding engine (via llama.cpp on the native side).
 *
 * [ensureLoaded] copies the bundled GGUF out of assets once and loads it. It is safe to call
 * from a background thread and returns false when the model or the native library is absent.
 */
object BgeEngine {
    private const val TAG = "BgeEngine"
    private const val DEFAULT_ASSET_PATH = "models/bge-small-en-v1.5.Q8_0.gguf"

    @Volatile
    private var loaded = false

    @Volatile
    private var dim = 0

    fun isLoaded(): Boolean = loaded

    fun dimension(): Int = dim

    /** Loads the BGE model if not yet loaded; returns false if unavailable. */
    @Synchronized
    fun ensureLoaded(context: Context): Boolean {
        if (loaded) return true
        if (!NativeLib.load()) {
            Log.w(TAG, "native library unavailable; embeddings disabled")
            return false
        }
        try {
            context.assets.open(DEFAULT_ASSET_PATH).use { /* probe */ }
        } catch (e: Exception) {
            Log.w(TAG, "no bundled BGE model at $DEFAULT_ASSET_PATH")
            return false
        }
        val path = context.filesDir.resolve("models").resolve("bge-small-en-v1.5.Q8_0.gguf")
        if (!path.exists()) {
            try {
                context.assets.open(DEFAULT_ASSET_PATH).use { input ->
                    path.parentFile?.mkdirs()
                    input.copyTo(path.outputStream())
                }
            } catch (e: Exception) {
                Log.e(TAG, "could not copy BGE model: ${e.message}")
                path.delete()
                return false
            }
        }
        if (!NativeLib.loadBge(path.absolutePath)) {
            Log.e(TAG, "loadBge failed for ${path.absolutePath}")
            return false
        }
        dim = NativeLib.bgeDimension()
        loaded = dim > 0
        Log.i(TAG, "BGE loaded (dim=$dim)")
        return loaded
    }

    /** Embeds a text via llama.cpp. Returns null if not loaded or call failed. */
    fun embed(text: String): FloatArray? =
        if (!loaded) null else NativeLib.embedQuery(text)
}
