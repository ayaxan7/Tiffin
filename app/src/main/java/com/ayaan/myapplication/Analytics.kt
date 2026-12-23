package com.ayaan.myapplication

import android.util.Log

interface Analytics {
    fun kitchenListViewed()
    fun kitchenDetailViewed(kitchenId: String)
    fun paywallViewed(source: String)
    fun purchaseCompleted()
}

class LogcatAnalytics : Analytics {
    override fun kitchenListViewed() { Log.i("TiffinAnalytics", "kitchen_list_viewed") }
    override fun kitchenDetailViewed(kitchenId: String) { Log.i("TiffinAnalytics", "kitchen_detail_viewed kitchen_id=$kitchenId") }
    override fun paywallViewed(source: String) { Log.i("TiffinAnalytics", "paywall_viewed source=$source") }
    override fun purchaseCompleted() { Log.i("TiffinAnalytics", "purchase_completed") }
}
