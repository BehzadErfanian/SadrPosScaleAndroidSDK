package com.sadr.posscale.sample
import org.junit.Assert.*
import org.junit.Test
class StartupDisplayGateTest {
    @Test fun noReleaseBeforeFirstDrawEvenAfterLongColdStart() {
        val g=StartupDisplayGate();g.reset()
        assertTrue(g.update(1000,990))
        assertTrue(g.update(5000,4990))
        g.frameDrawn(5100)
        assertTrue(g.update(5110,5090))
        assertTrue(g.update(5200,5190))
        assertTrue(g.update(5400,5390))
        assertFalse(g.update(5600,5590))
    }
    @Test fun expiryOrInvalidRestartsQualification() {
        val g=StartupDisplayGate();g.reset();g.frameDrawn(0)
        assertTrue(g.update(50,40))
        assertTrue(g.update(250,240))
        assertTrue(g.update(300,null))
        assertTrue(g.update(400,390))
        assertTrue(g.update(600,590))
        assertFalse(g.update(800,790))
        assertFalse(g.update(801,null))
    }
    @Test fun timeoutIsOnlyStatusNotPermissionToDisplay() {
        val g=StartupDisplayGate();g.reset();g.frameDrawn(0)
        assertFalse(g.connecting(1000))
        assertTrue(g.update(1000,null))
        assertTrue(g.update(1100,1090))
        assertTrue(g.update(1300,1290))
        assertFalse(g.update(1500,1490))
    }
    @Test fun repeatedStampAndUiStallDoNotQualify() {
        val g=StartupDisplayGate();g.reset();g.frameDrawn(0)
        assertTrue(g.update(50,40))
        assertTrue(g.update(250,240))
        assertTrue(g.update(700,690))
        assertTrue(g.update(900,890))
        assertTrue(g.update(1100,890))
        assertFalse(g.update(1150,1140))
    }
    @Test fun privateModeAndOverloadNotHiddenAfterDraw() {
        val g=StartupDisplayGate();g.reset()
        assertTrue(g.update(100,null,true))
        g.frameDrawn(200)
        assertFalse(g.update(200,null,true))
        g.reset()
        assertTrue(g.update(300,290))
    }
}
