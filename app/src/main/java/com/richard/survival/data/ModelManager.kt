package com.richard.survival.data

import android.content.Context
import android.util.Log
import com.richard.survival.native.NativeLib
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Model manager: tracks local model GGUFs under [Context.filesDir]/models.
 * Phase 2: bge-small-en-v1.5 embeddings; Phase 3: adds Qwen2.5-1.5B-Instruct.
 */
object ModelManager {
    private const val TAG = "ModelManager"
    private const val USER_AGENT = "SurvivalAndroid/0.1"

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
            if (spec.sha256 != null && sha256Hex(dst) != spec.sha256) {
                Log.w(TAG, "sha256 mismatch for ${spec.id}; re-downloading")
                dst.delete()
            } else {
                return dst
            }
        }
        if (copyBundledAsset(context, spec, dst)) return dst
        if (!downloadFile(spec.url, dst)) return null
        if (spec.sha256 != null && sha256Hex(dst) != spec.sha256) {
            Log.e(TAG, "sha256 mismatch after downloading ${spec.id}")
            dst.delete()
            return null
        }
        return dst
    }

    private fun copyBundledAsset(context: Context, spec: ModelSpec, dst: File): Boolean {
        return try {
            context.assets.open("models/${spec.id}.gguf").use { input ->
                dst.parentFile?.mkdirs()
                dst.outputStream().use { output -> input.copyTo(output) }
            }
            if (spec.sha256 != null && sha256Hex(dst) != spec.sha256) {
                Log.w(TAG, "bundled ${spec.id} failed sha256 check; discarding")
                dst.delete()
                false
            } else {
                true
            }
        } catch (e: Exception) {
            Log.d(TAG, "no usable bundled asset for ${spec.id}: ${e.message}")
            dst.delete()
            false
        }
    }

    /** Downloads [url] to [dest] through a temp file, so a failed transfer never looks installed. */
    fun downloadFile(url: String, dest: File): Boolean {
        val tmp = File(dest.parentFile, "${dest.name}.part")
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", USER_AGENT)
            }
            connection.connect()
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                Log.w(TAG, "download $url -> HTTP ${connection.responseCode}")
                return false
            }
            dest.parentFile?.mkdirs()
            connection.inputStream.use { input ->
                tmp.outputStream().use { output -> input.copyTo(output, 8192) }
            }
            dest.delete()
            if (!tmp.renameTo(dest)) throw IOException("could not move ${tmp.name} to ${dest.name}")
            Log.i(TAG, "downloaded ${dest.length()} bytes -> ${dest.absolutePath}")
            true
        } catch (e: Exception) {
            Log.e(TAG, "download failed for $url: ${e.message}")
            false
        } finally {
            tmp.delete()
            connection?.disconnect()
        }
    }

    fun sha256Hex(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(8192)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }

    fun loadModel(context: Context, spec: ModelSpec): Boolean {
        val path = ensure(context, spec) ?: return false
        if (!NativeLib.load()) return false
        Log.i(TAG, "loading ${spec.id} from ${path.absolutePath}")
        return NativeLib.loadBge(path.absolutePath)
    }
}
