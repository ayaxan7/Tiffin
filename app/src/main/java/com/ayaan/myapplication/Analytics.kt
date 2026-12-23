package com.ayaan.myapplication

import android.util.Log

interface Analytics {
    fun kitchenListViewed()
    fun kitchenDetailViewed(kitchenId: String)
    fun paywallViewed(source: String)
    fun purchaseCompleted()
}

class LogcatAnalytics : Analytics {
    override fun kitchenListViewed() { Log.i("Analytics", "kitchen ist viewed") }
    override fun kitchenDetailViewed(kitchenId: String) { Log.i("Analytics", "kitchen detail $kitchenId viewed ") }
    override fun paywallViewed(source: String) { Log.i("Analytics", "paywall viewed with source=$source") }
    override fun purchaseCompleted() { Log.i("Analytics", "purchase completed") }
}
