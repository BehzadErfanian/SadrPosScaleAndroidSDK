package com.sadr.posscale.sdk

import org.junit.Assert.*
import org.junit.Test

class ScaleReadingTest {
    private val live = ScaleReading(true,"POS",true,"RESPONDING","WEIGHT",-125,true,null,1000,15)
    @Test fun freshnessBoundaryAndSign() {
        assertTrue(live.isFreshAt(1400))
        assertTrue(live.withoutStaleWeight(1400).weightGrams == -125)
        assertFalse(live.isFreshAt(1401))
        val expired = live.withoutStaleWeight(1401)
        assertNull(expired.weightGrams)
        assertFalse(expired.stable)
        assertEquals("NO_FRESH_DATA",expired.linkState)
        assertFalse(live.isFreshAt(999))
    }
    @Test fun disconnectedOrInvalidNeverYieldsWeight() {
        assertNull(live.copy(serviceActive=false).withoutStaleWeight(1001).weightGrams)
        assertNull(live.copy(status="OVERLOAD").withoutStaleWeight(1001).weightGrams)
        assertNull(live.copy(sampleElapsedRealtimeMs=null).withoutStaleWeight(1001).weightGrams)
        assertTrue(live.copy(weightGrams=0).withoutStaleWeight(1001).weightGrams == 0)
    }
    @Test fun modelCapabilities() {
        assertTrue(live.supportsManualTare)
        assertFalse(live.copy(commandMask=3).supportsClearTare)
        assertFalse(live.copy(commandMask=0).supportsZero)
    }
}
