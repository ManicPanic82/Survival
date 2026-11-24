package com.richard.survival.data

import android.content.Context
import android.util.Log
import com.richard.survival.native.NativeLib
import java.io.File
import java.security.MessageDigest

/**
 * Model manager: tracks local model GGUFs under [Context.filesDir]/models.
 * Phase 2: bge-small-en-v1.5 embeddings; Phase 3: adds Qwen2.5-1.5B-Instruct.
 */
object ModelManager {
    private const val TAG = "ModelManager"

    data class ModelSpec(
        val id: String,
        val url: String,
        val sha256: String? = null,
        val version: String = "0",
    )

    /** Canonical registry. Update when upgrading (see plan Phase 2/3). */
    val REGISTRY: List<ModelSpec> = listOf(
        ModelSpec(
            id = "bge-small-en-v1.5.Q8_0",
            url = "https://huggingface.co/CompendiumLabs/bge-small-en-v1.5-gguf/resolve/main/bge-small-en-v1.5-q8_0.gguf",
            version = "1",
        ),
    )

    fun modelsDir(context: Context): File = File(context.filesDir, "models").apply { mkdirs() }

    fun localPath(context: Context, spec: ModelSpec): File =
        modelsDir(context).resolve("${spec.id}.gguf")

    fun isInstalled(context: Context, spec: ModelSpec): Boolean = localPath(context, spec).exists()

    /** Copy bundled asset (if present) or download from URL. Returns path or null. */
    fun ensure(context: Context, spec: ModelSpec): File? {
        val dst = localPath(context, spec)
        if (dst.exists()) {
            if (spec.sha256 != null) {
                val hash = sha256Hex(dst)
                if (hash != spec.sha256) {
                    Log.w(TAG, "sha256 mismatch for ${spec.id}; re-downloading")
                    dst.delete()
                } else {
                    return dst
                }
            }
            return dst
        }
        try {
            context.assets.open("models/${spec.id}.gguf").use { inp ->
                dst.parentFile?.mkdirs()
                inp.copyTo(dst.outputStream())
            }
            return dst
        } catch (e: Exception) {
            Log.d(TAG, "no bundled asset for ${spec.id}, will download from ${spec.url}")
        }
        if (downloadFile(spec.url, dst)) return dst
        return null
    }

    fun downloadFile(url: String, dest: File): Boolean {
        try {
            val connection = java.net.URL(url).openConnection() as java.net.HttpURLConnection
            connection.instanceFollowRedirects = true
            connection.connectTimeout = 15000
            connection.readTimeout = 30000
            connection.connect()
            if (connection.responseCode != 200) {
                Log.w(TAG, "download ${url} -> HTTP ${connection.responseCode}")
                return false
            }
            dest.parentFile?.mkdirs()
            connection.inputStream.use { inp -> dest.outputStream().use { inp.copyTo(it, 8192) } }
            Log.i(TAG, "downloaded ${dest.length()} bytes -> ${dest.absolutePath}")
            return true
        } catch (e: Exception) {
            Log.e(TAG, "download failed for $url: ${e.message}")
            return false
        }
    }

    fun sha256Hex(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { inp ->
            val buf = ByteArray(8192)
            while (true) {
                val n = inp.read(buf)
                if (n <= 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    fun loadModel(context: Context, spec: ModelSpec): Boolean {
        val path = ensure(context, spec) ?: return false
        Log.i(TAG, "loading ${spec.id} from ${path.absolutePath}")
        return NativeLib.loadBge(path.absolutePath)
    }
}
