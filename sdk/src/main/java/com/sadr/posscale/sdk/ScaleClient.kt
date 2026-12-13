package com.sadr.posscale.sdk

import android.content.*
import android.os.*

/**
 * Main-thread asynchronous client. Binds only to the IPC bridge, never starts or stops the
 * weighing runtime. Close when finished. Requests are not replayed after disconnect/timeout.
 */
class ScaleClient(context: Context) : AutoCloseable {
    private val app = context.applicationContext
    private val handler = Handler(Looper.getMainLooper())
    private var remote: Messenger? = null
    private var bound = false
    private var nextId = 0
    private data class Pending(val callback: ScaleCallback, val timeout: Runnable)
    private val pending = mutableMapOf<Int, Pending>()
    val isConnected: Boolean get() = remote != null

    private val replies = Messenger(object : Handler(Looper.getMainLooper()) {
        override fun handleMessage(msg: Message) {
            if (msg.what != SdkWire.REPLY || msg.arg2 != SdkWire.VERSION) return
            val call = pending.remove(msg.arg1) ?: return
            handler.removeCallbacks(call.timeout)
            val reply = runCatching {
                val b = msg.data
                val error = b.getString("error")
                if (error != null) ScaleReply(error = error)
                else if (b.getBoolean("reading")) {
                    val reading = ScaleReading(
                        b.getBoolean("active"), b.getString("model"), b.getBoolean("usb"),
                        b.getString("link") ?: "DISCONNECTED", b.getString("status") ?: "UNKNOWN",
                        if (b.containsKey("grams")) b.getInt("grams") else null,
                        b.getBoolean("stable"),
                        if (b.containsKey("hardwareStable")) b.getBoolean("hardwareStable") else null,
                        if (b.containsKey("stamp")) b.getLong("stamp") else null,
                        b.getInt("commands")
                    ).withoutStaleWeight(SystemClock.elapsedRealtime())
                    ScaleReply(reading = reading)
                } else ScaleReply(accepted = b.getBoolean("accepted"))
            }.getOrElse { ScaleReply(error = "INVALID_REPLY") }
            call.callback.onReply(reply)
        }
    })

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, service: IBinder) {
            if (bound) remote = Messenger(service)
        }
        override fun onServiceDisconnected(name: ComponentName) {
            remote = null
            failPending("DISCONNECTED")
            // Android will reconnect this binding when the bridge returns.
        }
        override fun onBindingDied(name: ComponentName) {
            if (bound) {
                close()
                connect()
            }
        }
        override fun onNullBinding(name: ComponentName) { close() }
    }

    /** true means bind was requested, not that the runtime is running or connected. */
    fun connect(): Boolean {
        checkMain()
        if (bound) return true
        val intent = Intent().setComponent(ComponentName(SdkWire.PACKAGE, SdkWire.SERVICE))
        bound = try { app.bindService(intent, connection, Context.BIND_AUTO_CREATE) }
            catch (_: Exception) { false }
        return bound
    }

    fun read(callback: ScaleCallback) = request(SdkWire.READ, null, callback)
    fun zero(callback: ScaleCallback) = request(SdkWire.ZERO, null, callback)
    fun tare(callback: ScaleCallback) = request(SdkWire.TARE, null, callback)
    fun clearTare(callback: ScaleCallback) = request(SdkWire.CLEAR_TARE, null, callback)
    fun manualTare(grams: Int, callback: ScaleCallback) = request(SdkWire.MANUAL_TARE, grams, callback)

    private fun request(what: Int, grams: Int?, callback: ScaleCallback) {
        checkMain()
        val target = remote
        if (target == null) { callback.onReply(ScaleReply(error = "NOT_CONNECTED")); return }
        if (pending.size >= 8) { callback.onReply(ScaleReply(error = "BUSY")); return }
        if (what == SdkWire.MANUAL_TARE && (grams == null || grams !in 1..9990)) {
            callback.onReply(ScaleReply(error = "INVALID_GRAMS")); return
        }
        val id = ++nextId
        val timeout = Runnable {
            pending.remove(id)?.callback?.onReply(ScaleReply(error = "TIMEOUT"))
        }
        pending[id] = Pending(callback, timeout)
        handler.postDelayed(timeout, SdkWire.TIMEOUT_MS)
        val msg = Message.obtain(null, what, id, SdkWire.VERSION).apply {
            replyTo = replies
            data = Bundle().apply {
                putLong("deadline", SystemClock.elapsedRealtime() + SdkWire.TIMEOUT_MS)
                if (grams != null) putInt("grams", grams)
            }
        }
        try { target.send(msg) }
        catch (_: Exception) {
            remote = null
            failPending("DISCONNECTED")
        }
    }

    private fun failPending(error: String) {
        val calls = pending.values.toList()
        pending.clear()
        calls.forEach { handler.removeCallbacks(it.timeout) }
        calls.forEach { it.callback.onReply(ScaleReply(error = error)) }
    }

    override fun close() {
        checkMain()
        remote = null
        if (bound) {
            bound = false
            runCatching { app.unbindService(connection) }
        }
        failPending("DISCONNECTED")
    }

    private fun checkMain() {
        check(Looper.myLooper() == Looper.getMainLooper()) { "ScaleClient requires the main thread" }
    }
}
