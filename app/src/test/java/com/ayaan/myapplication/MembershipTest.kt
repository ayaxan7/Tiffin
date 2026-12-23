package com.ayaan.myapplication

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.ayaan.myapplication.data.*
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class MembershipTest {
    @get:Rule val temporary = TemporaryFolder()
    @Test fun sameSessionIsCountedOnlyOnce() {
        val first = MembershipRules.launch(Membership(), "one")
        assertEquals(1, first.launches)
        assertEquals(first, MembershipRules.launch(first, "one"))
    }
    @Test fun onlyThirdFreshSessionTriggersOffer() {
        var state = Membership()
        (1..5).forEach { count ->
            state = MembershipRules.launch(state, "session-$count")
            assertEquals(count, state.launches)
            assertEquals(if (count == 3) "session-3" else "", state.pendingSession)
        }
    }
    @Test fun paidMemberNeverGetsAutomaticOffer() {
        var state = MembershipRules.purchase(Membership(), 1000)
        (1..5).forEach { state = MembershipRules.launch(state, "$it"); assertEquals("", state.pendingSession) }
    }
    @Test fun duplicatePurchasePreservesOriginalTimestamps() {
        val first = MembershipRules.purchase(Membership(), 1000)
        assertEquals(first, MembershipRules.purchase(first, 9000))
        assertEquals(86_401_000L, first.renewalAt)
    }
    @Test fun renewalCrossesYearAndLeapDayExactly24HoursLater() {
        listOf("2026-12-31T20:15:00Z" to "2027-01-01T20:15:00Z", "2028-02-28T12:00:00Z" to "2028-02-29T12:00:00Z").forEach { (start, expected) ->
            assertEquals(Instant.parse(expected).toEpochMilli(), MembershipRules.firstRenewal(Instant.parse(start).toEpochMilli()))
        }
    }
    @Test fun firstRenewalIsElapsed24HoursAcrossDaylightSaving() {
        val start = Instant.parse("2026-03-08T06:00:00Z").toEpochMilli()
        assertEquals(86_400_000L, MembershipRules.firstRenewal(start) - start)
    }
    @Test fun monthlyBillingClampsShortMonthWithoutLosingOriginalAnchor() {
        val first = Instant.parse("2027-01-31T12:00:00Z").toEpochMilli()
        assertEquals(Instant.parse("2027-02-28T12:00:00Z").toEpochMilli(), MembershipRules.monthlyRenewal(first, 1, ZoneId.of("UTC")))
        assertEquals(Instant.parse("2027-03-31T12:00:00Z").toEpochMilli(), MembershipRules.monthlyRenewal(first, 2, ZoneId.of("UTC")))
    }
    @Test fun dataStoreSerializesRapidLaunchesAndPurchasesAndSurvivesReopen() = runBlocking {
        val file = temporary.newFolder().resolve("membership.preferences_pb")
        val job = SupervisorJob()
        val store = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job), produceFile = { file })
        val repo = MembershipRepository(store)
        coroutineScope { List(20) { async { repo.startSession("one") } }.awaitAll() }
        assertEquals(1, repo.membership.first().launches)
        repo.startSession("two"); repo.startSession("three")
        assertEquals("three", repo.membership.first().pendingSession)
        repo.dismiss()
        assertEquals("", repo.startSession("three").pendingSession)
        coroutineScope { List(20) { async { repo.purchase(1000L + it) } }.awaitAll() }
        val purchased = repo.membership.first()
        assertTrue(purchased.paid)
        assertEquals(purchased.purchasedAt + 86_400_000, purchased.renewalAt)
        job.cancelAndJoin()
        val reopenedJob = SupervisorJob()
        try {
            val reopened = MembershipRepository(PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + reopenedJob), produceFile = { file }))
            assertEquals(purchased, reopened.membership.first())
            assertEquals(purchased, reopened.purchase(999999))
            assertEquals("", reopened.startSession("four").pendingSession)
        } finally { reopenedJob.cancelAndJoin() }
    }
}
