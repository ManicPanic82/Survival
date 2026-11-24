package com.richard.survival

import android.app.Application
import android.util.Log
import com.richard.survival.data.BgeEngine
import com.richard.survival.data.DatabaseRepo
import com.richard.survival.data.HybridSearch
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
        NativeLib.load()
        if (BgeEngine.ensureLoaded(this)) {
            Log.i(TAG, "BGE embeddings ready (dim=${BgeEngine.dimension()})")
        }
    }

    companion object {
        const val TAG = "SurvivalApp"
    }
}
