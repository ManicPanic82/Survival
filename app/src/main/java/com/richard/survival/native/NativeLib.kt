package com.richard.survival.native

object NativeLib {
    private var loaded = false

    fun load(): Boolean {
        if (loaded) return true
        return try {
            System.loadLibrary("survival_native")
            loaded = true
            true
        } catch (e: UnsatisfiedLinkError) {
            false
        }
    }

    // --- Phase 1 (search) ---
    // --- Phase 2 (embeddings) ---
    fun loadBge(path: String): Boolean = nativeLoadBge(path)
    fun bgeDimension(): Int = nativeBgeDimension()
    fun embedQuery(text: String): FloatArray? = nativeEmbedQuery(text)

    // --- Phase 3 (LLM) ---
    fun generate(prompt: String, maxTokens: Int, onToken: (String) -> Unit) =
        nativeGenerate(prompt, maxTokens, onToken)

    fun shutdown() = nativeShutdown()

    private external fun nativeLoadBge(path: String): Boolean
    private external fun nativeBgeDimension(): Int
    private external fun nativeEmbedQuery(text: String): FloatArray?
    private external fun nativeGenerate(prompt: String, maxTokens: Int, onToken: (String) -> Unit)
    private external fun nativeShutdown()
}
