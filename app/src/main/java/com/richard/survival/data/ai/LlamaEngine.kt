package com.richard.survival.data.ai

import android.content.Context
import android.net.Uri
import android.util.Log
import com.richard.survival.BuildConfig
import com.richard.survival.native.NativeLib
import java.io.File
import java.io.IOException

/** One chat message. [role] is "user" or "assistant" (the system prompt is separate). */
data class ChatTurn(val role: String, val content: String)

/**
 * On-device chat model ("The Survivor", Qwen3.5-2B GGUF) loaded through llama.cpp.
 *
 * The GGUF is looked up in app storage. It can come from a bundled asset
 * (`assets/gguf/the-survivor.gguf`) or from a user import through the storage access
 * framework. Loading is blocking and must run off the main thread.
 */
object LlamaEngine {
    private const val TAG = "LlamaEngine"
    private const val MODEL_DIR = "models"
    private const val MODEL_NAME = "the-survivor.gguf"
    private const val ASSET_MODEL = "gguf/the-survivor.gguf"

    const val SYSTEM_PROMPT =
        "You are The Survivor, an offline survival and first-aid assistant. " +
            "Answer concisely and practically. In a life-threatening emergency, tell the user " +
            "to contact local emergency services. If you are unsure, say so instead of " +
            "inventing facts."

    @Volatile
    private var loaded = false

    fun modelFile(context: Context): File {
        val internal = File(context.filesDir, "$MODEL_DIR/$MODEL_NAME")
        if (internal.isFile) return internal
        // Debug builds may also keep the (large) GGUF in app-specific external storage,
        // which adb can populate directly: /sdcard/Android/data/<pkg>/files/models/.
        externalModel(context)?.let { return it }
        return internal
    }

    private fun externalModel(context: Context): File? =
        if (BuildConfig.DEBUG) {
            context.getExternalFilesDir(MODEL_DIR)?.resolve(MODEL_NAME)?.takeIf { it.isFile }
        } else {
            null
        }

    fun isModelAvailable(context: Context): Boolean =
        modelFile(context).isFile || assetExists(context)

    fun isLoaded(): Boolean = loaded

    private fun assetExists(context: Context): Boolean = try {
        context.assets.open(ASSET_MODEL).use { true }
    } catch (e: IOException) {
        false
    }

    /** Copies the bundled model (if any) into app storage. Null when no model is installed. */
    @Synchronized
    fun ensureModel(context: Context): File? {
        val target = File(context.filesDir, "$MODEL_DIR/$MODEL_NAME")
        if (target.isFile && target.length() > 0) return target
        val tmp = File(target.parentFile, "${target.name}.part")
        return try {
            context.assets.open(ASSET_MODEL).use { input ->
                target.parentFile?.mkdirs()
                tmp.outputStream().use { output -> input.copyTo(output, 1 shl 20) }
            }
            install(tmp, target)
            target
        } catch (e: IOException) {
            Log.w(TAG, "no bundled model: ${e.message}")
            tmp.delete()
            null
        }
    }

    /** Imports a user-picked GGUF into app storage. Blocking; call off the main thread. */
    @Synchronized
    fun importModel(context: Context, uri: Uri): File? {
        val target = modelFile(context)
        val tmp = File(target.parentFile, "${target.name}.part")
        return try {
            val input = context.contentResolver.openInputStream(uri)
                ?: throw IOException("cannot open $uri")
            input.use { source ->
                target.parentFile?.mkdirs()
                tmp.outputStream().use { output -> source.copyTo(output, 1 shl 20) }
            }
            install(tmp, target)
            target
        } catch (e: Exception) {
            Log.e(TAG, "import failed: ${e.message}")
            tmp.delete()
            null
        }
    }

    private fun install(tmp: File, target: File) {
        target.delete()
        if (!tmp.renameTo(target)) throw IOException("cannot move model into place")
    }

    /** Loads the model into memory. Blocking; call off the main thread. */
    @Synchronized
    fun load(context: Context): Boolean {
        if (loaded) return true
        if (!NativeLib.load()) return false
        val file = ensureModel(context) ?: externalModel(context) ?: return false
        loaded = NativeLib.loadModel(file.absolutePath)
        Log.i(
            TAG,
            if (loaded) "model loaded (${file.length()} bytes)" else "model failed to load",
        )
        return loaded
    }

    /**
     * Streams a reply for [messages] on the calling thread. [onToken] receives each text piece
     * and returns false to stop. Returns false when the model is not loaded.
     */
    fun generate(
        messages: List<ChatTurn>,
        maxTokens: Int = 256,
        onToken: (String) -> Boolean,
    ): Boolean {
        if (!loaded || messages.isEmpty()) return false
        NativeLib.generate(
            SYSTEM_PROMPT,
            messages.map { it.role }.toTypedArray(),
            messages.map { it.content }.toTypedArray(),
            maxTokens,
            NativeLib.TokenCallback { piece -> onToken(piece) },
        )
        return true
    }

    fun cancel() = NativeLib.cancelGeneration()

    @Synchronized
    fun unload() {
        if (loaded) NativeLib.unloadModel()
        loaded = false
    }
}
