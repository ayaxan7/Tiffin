package com.ayaan.myapplication

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ayaan.myapplication.data.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface KitchenState {
    data object Loading : KitchenState
    data object Empty : KitchenState
    data class Error(val message: String) : KitchenState
    data class Success(val kitchens: List<Kitchen>) : KitchenState
}
data class AppState(val initialized: Boolean = false, val storageError: String? = null,
    val membership: Membership = Membership(), val kitchens: KitchenState = KitchenState.Loading,
    val paywall: String? = null, val quoteAt: Long = 0, val busy: Boolean = false, val actionError: String? = null)

class TiffinViewModel(private val kitchens: KitchenRepository, private val membership: MembershipRepository,
    private val saved: SavedStateHandle, private val analytics: Analytics, private val session: String) : ViewModel() {
    private val mutable = MutableStateFlow(AppState())
    val state = mutable.asStateFlow()
    private var initJob: Job? = null
    private var loadJob: Job? = null
    init { initialize(); reloadKitchens() }
    fun initialize() {
        if (initJob?.isActive == true) return
        mutable.update { it.copy(storageError = null) }
        initJob = viewModelScope.launch {
            try {
                val member = membership.startSession(session)
                val source = if (member.paid) null else saved.get<String>("paywall")
                    ?: if (member.pendingSession == session) "third_launch" else null
                val quote = saved.get<Long>("quote") ?: System.currentTimeMillis()
                saved["paywall"] = source; saved["quote"] = quote
                mutable.update { it.copy(initialized = true, membership = member, paywall = source, quoteAt = quote) }
                membership.membership.collect { value ->
                    mutable.update { it.copy(membership = value, paywall = if (value.paid) null else it.paywall) }
                }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { mutable.update { it.copy(initialized = false, storageError = "We couldn’t read your membership. Please retry.") } }
        }
    }
    fun reloadKitchens() {
        if (loadJob?.isActive == true) return
        mutable.update { it.copy(kitchens = KitchenState.Loading) }
        loadJob = viewModelScope.launch {
            try {
                val result = kitchens.load()
                mutable.update { it.copy(kitchens = if (result.isEmpty()) KitchenState.Empty else KitchenState.Success(result)) }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { mutable.update { it.copy(kitchens = KitchenState.Error("Our kitchen menu couldn’t be loaded. Please try again.")) } }
        }
    }
    fun subscribe() {
        val current = mutable.value
        if (!current.initialized || current.membership.paid || current.paywall != null || current.busy) return
        val now = System.currentTimeMillis()
        saved["paywall"] = "subscribe"; saved["quote"] = now
        mutable.update { it.copy(paywall = "subscribe", quoteAt = now, actionError = null) }
    }
    fun dismissPaywall() {
        if (mutable.value.busy) return
        mutable.update { it.copy(busy = true) }
        viewModelScope.launch {
            try {
                membership.dismiss()
                saved["paywall"] = null
                mutable.update { it.copy(paywall = null, busy = false, actionError = null) }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { mutable.update { it.copy(busy = false, actionError = "Couldn’t save that. Please try again.") } }
        }
    }
    fun purchase() {
        val current = mutable.value
        if (!current.initialized || current.membership.paid || current.busy || current.paywall == null) return
        mutable.update { it.copy(busy = true, actionError = null) }
        viewModelScope.launch {
            try {
                val result = membership.purchase(System.currentTimeMillis())
                saved["paywall"] = null
                mutable.update { it.copy(membership = result, paywall = null, busy = false) }
                analytics.purchaseCompleted()
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { mutable.update { it.copy(busy = false, actionError = "Purchase wasn’t saved. No money was charged. Please retry.") } }
        }
    }
    // A saved visibility key survives rotation/process restoration; a real screen change permits a new event.
    fun viewed(key: String) {
        if (saved.get<String>("visible_screen") == key) return
        saved["visible_screen"] = key
        when {
            key == "kitchens" -> analytics.kitchenListViewed()
            key.startsWith("detail/") -> analytics.kitchenDetailViewed(key.substringAfter('/'))
            key.startsWith("paywall/") -> analytics.paywallViewed(key.substringAfter('/'))
        }
    }
}
