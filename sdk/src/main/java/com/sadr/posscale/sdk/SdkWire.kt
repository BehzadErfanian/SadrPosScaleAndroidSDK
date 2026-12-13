package com.sadr.posscale.sdk

/** Versioned IPC contract shared with the installed SADR service; applications use ScaleClient. */
object SdkWire {
    const val VERSION = 1
    const val PACKAGE = "com.sadr.posscale"
    const val SERVICE = "com.sadr.posscale.SdkBridgeService"
    const val READ_PERMISSION = "com.sadr.posscale.permission.READ_SCALE"
    const val CONTROL_PERMISSION = "com.sadr.posscale.permission.CONTROL_SCALE"
    const val READ = 1
    const val ZERO = 2
    const val TARE = 3
    const val CLEAR_TARE = 4
    const val MANUAL_TARE = 5
    const val REPLY = 100
    const val TIMEOUT_MS = 1500L
}
