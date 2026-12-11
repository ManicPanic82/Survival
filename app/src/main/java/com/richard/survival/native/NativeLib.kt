package com.richard.survival.native

import android.os.Build
import android.util.Log
import java.io.File

/**
 * JNI bridge for libsurvival_native.
 *
 * Every call is guarded by [load]: on a device where the native library is missing or built for
 * the wrong ABI the app degrades to keyword-only search instead of crashing with
 * UnsatisfiedLinkError.
 */
object NativeLib {
    private const val TAG = "NativeLib"

    /** Receives streamed text. Return false from [onToken] to stop generation. */
    fun interface TokenCallback {
        fun onToken(piece: String): Boolean
    }

    @Volatile
    private var loaded = false

    fun load(): Boolean {
        if (loaded) return true
        val fast = fastVariantSupported()
        val name = if (fast) "survival_native_dp" else "survival_native"
        return try {
            System.loadLibrary(name)
            loaded = true
            Log.i(TAG, "loaded $name")
            true
        } catch (e: UnsatisfiedLinkError) {
            if (fast) {
                Log.w(TAG, "fast variant unavailable, falling back: ${e.message}")
                loadBaseline()
            } else {
                Log.e(TAG, "survival_native unavailable: ${e.message}")
                false
            }
        }
    }

    private fun loadBaseline(): Boolean = try {
        System.loadLibrary("survival_native")
        loaded = true
        Log.i(TAG, "loaded survival_native")
        true
    } catch (e: UnsatisfiedLinkError) {
        Log.e(TAG, "survival_native unavailable: ${e.message}")
        false
    }

    /** The dotprod variant is arm64-only and only safe on CPUs advertising it. */
    private fun fastVariantSupported(): Boolean =
        Build.SUPPORTED_ABIS.firstOrNull() == "arm64-v8a" && hasDotprod()

    private fun hasDotprod(): Boolean = try {
        File("/proc/cpuinfo").readText().let(::supportsDotprod)
    } catch (e: Exception) {
        false
    }

    /** arm64 Linux advertises dot product as `asimddp`; some kernels use `dotprod`. */
    internal fun supportsDotprod(cpuInfo: String): Boolean =
        cpuInfo.lineSequence()
            .filter { it.startsWith("Features") || it.startsWith("flags") }
            .any { line ->
                line.substringAfter(':').split(' ')
                    .any { it == "asimddp" || it == "dotprod" }
            }

    fun isLoaded(): Boolean = loaded

    // --- Phase 2 (embeddings) ---
    fun loadBge(path: String): Boolean = guard(false) { nativeLoadBge(path) }
    fun bgeDimension(): Int = guard(0) { nativeBgeDimension() }
    fun embedQuery(text: String): FloatArray? = guard(null) { nativeEmbedQuery(text) }

    // --- Phase 3 (LLM) ---
    fun loadModel(path: String): Boolean = guard(false) { nativeLoadModel(path) }
    fun isModelLoaded(): Boolean = guard(false) { nativeIsModelLoaded() }

    fun generate(
        systemPrompt: String?,
        roles: Array<String>,
        contents: Array<String>,
        maxTokens: Int,
        callback: TokenCallback,
    ) {
        if (!loaded) return
        try {
            nativeGenerate(systemPrompt, roles, contents, maxTokens, callback)
        } catch (e: UnsatisfiedLinkError) {
            Log.e(TAG, "generate failed: ${e.message}")
        }
    }

    fun cancelGeneration() {
        if (!loaded) return
        try {
            nativeCancelGeneration()
        } catch (e: UnsatisfiedLinkError) {
            Log.e(TAG, "cancel failed: ${e.message}")
        }
    }

    fun unloadModel() {
        if (!loaded) return
        try {
            nativeUnloadModel()
        } catch (e: UnsatisfiedLinkError) {
            Log.e(TAG, "unload failed: ${e.message}")
        }
    }

    fun shutdown() {
        if (!loaded) return
        try {
            nativeShutdown()
        } catch (e: UnsatisfiedLinkError) {
            Log.e(TAG, "shutdown failed: ${e.message}")
        }
    }

    /** Runs [block] only when the library is loaded, falling back to [default] otherwise. */
    private inline fun <T> guard(default: T, block: () -> T): T {
        if (!loaded) return default
        return try {
            block()
        } catch (e: UnsatisfiedLinkError) {
            Log.e(TAG, "native call failed: ${e.message}")
            default
        }
    }

    private external fun nativeLoadBge(path: String): Boolean
    private external fun nativeBgeDimension(): Int
    private external fun nativeEmbedQuery(text: String): FloatArray?
    private external fun nativeLoadModel(path: String): Boolean
    private external fun nativeIsModelLoaded(): Boolean
    private external fun nativeGenerate(
        systemPrompt: String?,
        roles: Array<String>,
        contents: Array<String>,
        maxTokens: Int,
        callback: TokenCallback,
    )
    private external fun nativeCancelGeneration()
    private external fun nativeUnloadModel()
    private external fun nativeShutdown()
}
