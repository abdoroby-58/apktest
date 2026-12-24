package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.security.LocalAdminAuthStore
import com.example.core.security.SecureSessionStore
import com.example.core.security.UrlValidator
import com.example.core.tap.SpeedPreset
import com.example.data.local.LocalUserEntity
import com.example.data.local.MindTapDatabase
import com.example.data.repository.LocalMindTapRepository
import com.example.data.repository.LocalTapDeductionResult
import com.example.data.repository.TapRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36]) // Pinned to 36 for Robolectric 4.16.1 compatibility
class ExampleRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: MindTapDatabase
    private lateinit var sessionStore: SecureSessionStore
    private lateinit var repo: LocalMindTapRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, MindTapDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        sessionStore = SecureSessionStore(context)
        repo = LocalMindTapRepository(db, sessionStore)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun appName_matchesMindTap() {
        assertEquals("MIND TAP", context.getString(R.string.app_name))
    }

    @Test
    fun destinations_areAllInitializedAndDistinct() {
        val destinations = com.example.ui.MindTapDestination.entries
        assertEquals(4, destinations.size)
        assertEquals(4, destinations.map { it.route }.distinct().size)
    }

    @Test
    fun welcomeBonus_grantedExactlyOnceAndPersistsAcrossReProvision() = runTest {
        val first = repo.ensureLocalProfileProvisioned(nowMs = 1_000L)
        assertEquals(1000L, first.tapBalance)
        assertTrue(first.welcomeBonusGranted)

        // Deduct 250 taps
        val deduct = repo.deductTapsAtomic(250, idempotencyKey = "k1", nowMs = 2_000L)
        assertTrue(deduct is LocalTapDeductionResult.Success)
        assertEquals(750L, (deduct as LocalTapDeductionResult.Success).newBalance)

        // Re-running provisioning (simulating app restart) must NOT re-grant 1000 taps
        val second = repo.ensureLocalProfileProvisioned(nowMs = 3_000L)
        assertEquals(750L, second.tapBalance)
        assertEquals(250L, second.totalTapsUsed)
    }

    @Test
    fun deductTaps_idempotencyPreventsDoubleChargingAndNegativeBalance() = runTest {
        repo.ensureLocalProfileProvisioned()

        val r1 = repo.deductTapsAtomic(100, idempotencyKey = "dup-key")
        val r2 = repo.deductTapsAtomic(100, idempotencyKey = "dup-key")
        assertTrue(r1 is LocalTapDeductionResult.Success)
        assertTrue(r2 is LocalTapDeductionResult.Success)
        assertFalse((r1 as LocalTapDeductionResult.Success).replayed)
        assertTrue((r2 as LocalTapDeductionResult.Success).replayed)
        assertEquals(900L, r2.newBalance)

        // Attempt to deduct more than remaining balance
        val over = repo.deductTapsAtomic(950, idempotencyKey = "over-key")
        assertTrue(over is LocalTapDeductionResult.InsufficientBalance)
        assertEquals(900L, (over as LocalTapDeductionResult.InsufficientBalance).currentBalance)
    }

    @Test
    fun deductTaps_concurrentCallsAreAtomicAndExact() = runTest {
        repo.ensureLocalProfileProvisioned()

        val results = (1..20).map { idx ->
            async {
                repo.deductTapsAtomic(1, idempotencyKey = "conc-$idx")
            }
        }.awaitAll()

        assertTrue(results.all { it is LocalTapDeductionResult.Success })
        val user = repo.userProfile.first()
        assertNotNull(user)
        assertEquals(980L, user!!.tapBalance)
        assertEquals(20L, user.totalTapsUsed)
    }

    @Test
    fun subscriptionFlow_pendingUntilApprovedThenRevertsOnExpiryWithoutNewBonus() = runTest {
        val start = 1_700_000_000_000L
        repo.ensureLocalProfileProvisioned(nowMs = start)
        repo.deductTapsAtomic(600, idempotencyKey = "spend", nowMs = start + 100)

        val submitted = repo.submitSubscriptionRequest(nowMs = start + 200)
        assertFalse(submitted.whatsappConfigured)

        // Must NOT activate Premium automatically
        val beforeApprove = repo.userProfile.first()!!
        assertFalse(beforeApprove.hasActivePremium(start + 300))

        // Admin approves locally
        val approve = repo.adminReviewSubscriptionRequest(
            requestId = submitted.requestId,
            approve = true,
            adminNote = "مؤكد",
            nowMs = start + 400
        )
        assertTrue(approve.isSuccess)
        val afterApprove = repo.userProfile.first()!!
        assertTrue(afterApprove.hasActivePremium(start + 500))

        // Tapping under active Premium does NOT consume free balance
        val premTap = repo.deductTapsAtomic(5, idempotencyKey = "prem-tap", nowMs = start + 600)
        assertTrue((premTap as LocalTapDeductionResult.Success).isPremiumUnlimited)
        assertEquals(400L, premTap.newBalance)

        // After 31 days, subscription expires automatically without deleting balance or granting bonus
        val afterExpiryMs = start + 31L * 24 * 60 * 60 * 1000
        val afterExpiry = repo.ensureLocalProfileProvisioned(nowMs = afterExpiryMs)
        assertFalse(afterExpiry.hasActivePremium(afterExpiryMs))
        assertEquals(LocalUserEntity.TIER_FREE, afterExpiry.subscriptionTier)
        assertEquals(LocalUserEntity.SUB_STATUS_EXPIRED, afterExpiry.subscriptionStatus)
        assertEquals(400L, afterExpiry.tapBalance)
    }

    @Test
    fun localAdminPin_hashesAndVerifiesSafely() {
        val pinStore = LocalAdminAuthStore(context)
        assertFalse(pinStore.setPin("12")) // too short
        assertTrue(pinStore.setPin("4829"))
        assertTrue(pinStore.isPinConfigured())
        assertTrue(pinStore.verifyPin("4829"))
        assertFalse(pinStore.verifyPin("0000"))
    }

    @Test
    fun localSessionsAndWhatsappLinkValidation_workOffline() = runTest {
        val tapRepo = TapRepository(db.tapSessionDao())
        tapRepo.recordCompletedSession(1000L, 2000L, 12, 220L, SpeedPreset.MEDIUM)
        assertEquals(12L, tapRepo.totalTapsAllTime.first())

        repo.ensureLocalProfileProvisioned()
        repo.adminUpdateConfig(1000L, 200L, 30L, "201000000000")
        val req = repo.submitSubscriptionRequest()
        assertTrue(req.whatsappConfigured)
        assertTrue(UrlValidator.isSafeHttpsUrl(req.whatsappUrl))
    }

    @Test
    fun installId_isPersistentRandomUuidWithoutHardwareAccess() {
        val first = sessionStore.getOrCreateAppInstallId()
        val second = sessionStore.getOrCreateAppInstallId()
        assertEquals(first, second)
        assertTrue(first.length >= 32)
    }
}
