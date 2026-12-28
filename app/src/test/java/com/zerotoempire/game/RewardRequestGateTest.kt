package com.zerotoempire.game

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RewardRequestGateTest {
    @Test fun requestIsOneShotUntilReleased() {
        val gate = RewardRequestGate()
        val offline = requireNotNull(gate.request(RewardPlacement.DOUBLE_OFFLINE_EARNINGS))
        assertNull(gate.request(RewardPlacement.PROFIT_BOOST))
        gate.cancel(RewardPlacement.DOUBLE_OFFLINE_EARNINGS)
        val next = requireNotNull(gate.request(RewardPlacement.DOUBLE_OFFLINE_EARNINGS))
        // An older ad can report both its reward and close after another tap.
        assertFalse(gate.consume(offline))
        assertFalse(gate.consume(offline))
        assertTrue(gate.isCurrent(next))
    }

    @Test fun consumeRequiresPendingRequestAndIsOneShot() {
        val gate = RewardRequestGate()
        val boost = requireNotNull(gate.request(RewardPlacement.PROFIT_BOOST))
        assertTrue(gate.consume(boost))
        assertFalse(gate.consume(boost))
        assertFalse(gate.isCurrent(boost))
    }

    @Test fun releaseIsIdempotent() {
        val gate = RewardRequestGate()
        gate.cancel()
        val boost = requireNotNull(gate.request(RewardPlacement.PROFIT_BOOST))
        gate.cancel(RewardPlacement.DOUBLE_OFFLINE_EARNINGS)
        assertTrue(gate.isCurrent(boost))
        gate.cancel()
        gate.cancel()
        assertFalse(gate.isCurrent(boost))
        assertFalse(gate.consume(boost))
    }
}
