package com.richard.survival

import android.app.Application
import android.util.Log
import com.richard.survival.data.DatabaseRepo
import com.richard.survival.data.HybridSearch

class SurvivalApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        val opened = DatabaseRepo.open(this)
        if (!opened) {
            Log.w(TAG, "corpus failed to open; Home search will return no hits")
        } else {
            HybridSearch.loadCorpus()
        }
    }

    companion object {
        const val TAG = "SurvivalApp"
    }
}
