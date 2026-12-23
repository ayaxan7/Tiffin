package com.ayaan.myapplication.data

import java.time.Instant
import java.time.ZoneId

data class MenuDay(val day: String, val meal: String)
data class Kitchen(val id: String, val name: String, val cuisine: String, val price: Int,
    val vegetarian: Boolean, val rating: Double, val neighbourhood: String, val description: String,
    val menu: List<MenuDay>)

data class Membership(val launches: Int = 0, val lastSession: String = "", val paid: Boolean = false,
    val purchasedAt: Long = 0, val renewalAt: Long = 0, val pendingSession: String = "")

object MembershipRules {
    fun launch(current: Membership, session: String): Membership {
        require(session.isNotBlank())
        if (current.lastSession == session) return current
        val count = current.launches + 1
        return current.copy(launches = count, lastSession = session,
            pendingSession = if (count == 3 && !current.paid) session else "")
    }
    fun purchase(current: Membership, now: Long): Membership = if (current.paid) current else
        current.copy(paid = true, purchasedAt = now, renewalAt = firstRenewal(now), pendingSession = "")
    fun firstRenewal(now: Long): Long = Instant.ofEpochMilli(now).plusSeconds(24 * 60 * 60).toEpochMilli()
    fun monthlyRenewal(first: Long, months: Long, zone: ZoneId): Long =
        Instant.ofEpochMilli(first).atZone(zone).plusMonths(months).toInstant().toEpochMilli()
}
