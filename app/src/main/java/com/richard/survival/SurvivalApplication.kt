package com.richard.survival

import android.app.ActivityManager
import android.app.Application
import android.util.Log
import com.richard.survival.data.BgeEngine
import com.richard.survival.data.DatabaseRepo
import com.richard.survival.data.HybridSearch
import com.richard.survival.data.ai.LlamaEngine
import com.richard.survival.native.NativeLib

class SurvivalApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        val opened = DatabaseRepo.open(this)
        if (!opened) {
            Log.w(TAG, "corpus failed to open; Home search will return no hits")
        } else {
            HybridSearch.loadCorpus()
        }
        if (!NativeLib.load()) {
            Log.w(TAG, "native library unavailable; AI and embeddings disabled")
            return
        }
        // Warm the assistant model in the background so it is ready before an emergency
        // question. Loading costs ~1.3 GB, so low-RAM devices load lazily instead.
        Thread({
            if (BgeEngine.ensureLoaded(this@SurvivalApplication)) {
                Log.i(TAG, "BGE embeddings ready (dim=${BgeEngine.dimension()})")
            }
            if (!isLowRamDevice() && LlamaEngine.load(this@SurvivalApplication)) {
                Log.i(TAG, "assistant model ready")
            }
        }, "model-load").start()
    }

    private fun isLowRamDevice(): Boolean =
        getSystemService(ActivityManager::class.java)?.isLowRamDevice == true

    companion object {
        const val TAG = "SurvivalApp"
    }
}
