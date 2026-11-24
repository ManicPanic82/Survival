package com.richard.survival.data

import android.util.Log
import com.richard.survival.native.NativeLib

/**
 * bge-small-en-v1.5 embedding engine (via llama.cpp on the native side).
 *
 * Usage:
 *   BgeEngine.ensureLoaded(context)  // Loads from assets/models/bge-small-en-v1.5.Q8_0.gguf, or user copy
 *   BgeEngine.isLoaded
 *   VectorStore.embeddings loaded via embedChunks()
 */
object BgeEngine {
    private const val TAG = "BgeEngine"
    private const val DEFAULT_ASSET_PATH = "models/bge-small-en-v1.5.Q8_0.gguf"

    private var loaded = false
    private var dim = 0

    fun isLoaded(): Boolean = loaded

    fun dimension(): Int = dim

    /** Loads the BGE model if not yet loaded; returns false if unavailable. */
    fun ensureLoaded(context: android.content.Context): Boolean {
        if (loaded) return true
        try {
            context.assets.open(DEFAULT_ASSET_PATH).use { /* probe */ }
        } catch (e: Exception) {
            Log.w(TAG, "no bundled BGE model at $DEFAULT_ASSET_PATH")
            return false
        }
        val path = context.filesDir.resolve("models").resolve("bge-small-en-v1.5.Q8_0.gguf")
        if (!path.exists()) {
            context.assets.open(DEFAULT_ASSET_PATH).use { input ->
                path.parentFile?.mkdirs()
                input.copyTo(path.outputStream())
            }
        }
        if (!NativeLib.loadBge(path.absolutePath)) {
            Log.e(TAG, "loadBge failed for ${path.absolutePath}")
            return false
        }
        loaded = true
        dim = NativeLib.bgeDimension()
        Log.i(TAG, "BGE loaded (dim=$dim)")
        return true
    }

    /** Embeds a text via llama.cpp. Returns null if not loaded or call failed. */
    fun embed(text: String): FloatArray? =
        if (!loaded) null else NativeLib.embedQuery(text)
}
