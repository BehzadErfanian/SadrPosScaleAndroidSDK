package com.sadr.posscale.sample

/** Qualify live presentation only after the first UI frame has actually drawn.
 * Never extend the 400 ms source lifetime or use an elapsed-time-only release.
 */
internal class StartupDisplayGate {
    private var drawnAt: Long?=null
    private var firstValidAt: Long?=null
    private var lastObservation: Long?=null
    private var lastStamp: Long?=null
    private var distinct=0
    var waiting=true
        private set
    fun reset() {
        drawnAt=null
        clearRun()
        waiting=true
    }
    fun frameDrawn(now: Long) {
        if(drawnAt==null) {drawnAt=now;clearRun()}
    }
    private fun clearRun() {
        firstValidAt=null
        lastObservation=null
        lastStamp=null
        distinct=0
    }
    fun connecting(now: Long): Boolean = waiting && (drawnAt?.let {now-it<1000L} ?: true)
    fun update(now: Long,stamp: Long?,nonWeighing: Boolean=false): Boolean {
        if(!waiting) return false
        val draw=drawnAt ?: return true
        if(nonWeighing) { waiting=false;return false }
        val valid=stamp!=null && stamp>=draw && now-stamp in 0L..400L
        if(!valid) {clearRun();return true}
        if(lastObservation?.let {now-it !in 0L..250L}==true ||
            lastStamp?.let {stamp!!<it}==true) clearRun()
        if(firstValidAt==null) firstValidAt=now
        if(stamp!=lastStamp) {distinct++;lastStamp=stamp}
        lastObservation=now
        if(distinct>=3 && now-firstValidAt!!>=400L && now-stamp!!<=150L) waiting=false
        return waiting
    }
}
