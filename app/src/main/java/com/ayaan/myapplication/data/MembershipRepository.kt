package com.ayaan.myapplication.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.map

val Context.membershipStore by preferencesDataStore(name = "tiffin_membership")

class MembershipRepository(private val store: DataStore<Preferences>) {
    private object Keys {
        val launches = intPreferencesKey("launch_count")
        val session = stringPreferencesKey("last_session")
        val paid = booleanPreferencesKey("paid")
        val purchased = longPreferencesKey("purchase_timestamp")
        val renewal = longPreferencesKey("renewal_timestamp")
        val pending = stringPreferencesKey("pending_paywall_session")
    }
    private fun read(p: Preferences) = Membership(p[Keys.launches] ?: 0, p[Keys.session] ?: "",
        p[Keys.paid] ?: false, p[Keys.purchased] ?: 0, p[Keys.renewal] ?: 0, p[Keys.pending] ?: "")
    val membership = store.data.map(::read)
    private suspend fun change(transform: (Membership) -> Membership): Membership {
        val result = store.edit { p ->
            val value = transform(read(p))
            p[Keys.launches] = value.launches; p[Keys.session] = value.lastSession
            p[Keys.paid] = value.paid; p[Keys.purchased] = value.purchasedAt
            p[Keys.renewal] = value.renewalAt; p[Keys.pending] = value.pendingSession
        }
        return read(result)
    }
    suspend fun startSession(id: String) = change { MembershipRules.launch(it, id) }
    suspend fun dismiss() = change { it.copy(pendingSession = "") }
    suspend fun purchase(now: Long) = change { MembershipRules.purchase(it, now) }
}
