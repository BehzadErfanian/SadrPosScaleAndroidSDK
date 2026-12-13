package com.sadr.posscale.sdk

/** Immutable snapshot. Weight is integer grams, null when unavailable; never substitute zero. */
data class ScaleReading(
    val serviceActive: Boolean,
    val model: String?,
    val usbOpen: Boolean,
    val linkState: String,
    val status: String,
    val weightGrams: Int?,
    val stable: Boolean,
    val hardwareStable: Boolean?,
    val sampleElapsedRealtimeMs: Long?,
    val commandMask: Int
) {
    val supportsZero: Boolean get() = commandMask and 1 != 0
    val supportsTare: Boolean get() = commandMask and 2 != 0
    val supportsClearTare: Boolean get() = commandMask and 4 != 0
    val supportsManualTare: Boolean get() = commandMask and 8 != 0

    /** Use SystemClock.elapsedRealtime() on this same device when consuming a cached reading. */
    fun isFreshAt(nowMs: Long): Boolean {
        val stamp = sampleElapsedRealtimeMs ?: return false
        return serviceActive && usbOpen && linkState == "RESPONDING" && status == "WEIGHT" &&
            weightGrams != null && stamp >= 0 && nowMs >= stamp && nowMs - stamp <= 400
    }

    fun withoutStaleWeight(nowMs: Long): ScaleReading =
        if (isFreshAt(nowMs)) this else copy(
            linkState = if (linkState == "RESPONDING" && weightGrams != null) "NO_FRESH_DATA" else linkState,
            status = if (status == "WEIGHT") "UNKNOWN" else status,
            weightGrams = null, stable = false, hardwareStable = null, sampleElapsedRealtimeMs = null
        )
}

/** accepted=true means queued by the existing runtime, not a physical ACK or completed action. */
data class ScaleReply(val reading: ScaleReading? = null, val accepted: Boolean = false,
                      val error: String? = null)

fun interface ScaleCallback { fun onReply(reply: ScaleReply) }
