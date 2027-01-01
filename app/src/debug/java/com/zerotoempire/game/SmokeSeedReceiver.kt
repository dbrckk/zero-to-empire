package com.zerotoempire.game

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking

/** Debug-only state seeder used by the emulator functional smoke. */
class SmokeSeedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_SEED) return
        val requestedCash = (intent.getStringExtra(EXTRA_CASH_TEXT)?.trim()?.toDoubleOrNull()
            ?: intent.getLongExtra(EXTRA_CASH, DEFAULT_CASH).toDouble())
            .takeIf { it.isFinite() }
            ?.coerceIn(0.0, EconomyMath.MAX_VALUE)
            ?: DEFAULT_CASH.toDouble()

        runBlocking(Dispatchers.IO) {
            val repository = GameRepository(context.applicationContext)
            val save = repository.load()
            val seededCash = maxOf(save.state.cash, requestedCash)
            val campaign = save.state.campaign
            val seededCampaign = if (intent.getBooleanExtra("expedition", false)) {
                val now = System.currentTimeMillis()
                val stages = intent.getIntExtra("expeditionStages", 17).coerceIn(0, 53)
                campaign.copy(steps = 30, journey = campaign.journey.copy(
                    guide = 63, report = null,
                    fleet = ExpeditionState(
                        stages = stages, launches = stages.toLong() + 1, destination = stages / 18,
                        started = now - 57_600_000, end = now - 1_000,
                    )
                ))
            } else campaign
            repository.save(
                s = save.state.copy(
                    campaign = seededCampaign,
                    cash = seededCash,
                    lifetimeCash = maxOf(save.state.lifetimeCash, seededCash),
                    allTimeCash = maxOf(save.state.allTimeCash, seededCash),
                ),
                m = save.meta.copy(onboardingCompleted = true),
                creditedPurchaseTokens = if (intent.getBooleanExtra("saveRecoveryFixture", false)) {
                    save.creditedPurchaseTokens + RECOVERY_RECEIPT
                } else save.creditedPurchaseTokens
            )
        }
    }

    companion object {
        private const val RECOVERY_RECEIPT = "debug-save-recovery-receipt"
        const val ACTION_SEED = "com.zerotoempire.game.DEBUG_SMOKE_SEED"
        const val EXTRA_CASH = "cash"
        const val EXTRA_CASH_TEXT = "cashText"
        const val DEFAULT_CASH = 3_000L
    }
}
