package com.m0h31h31.bamburfidreader.nfc

import android.app.Activity
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.MifareClassic
import android.nfc.tech.NfcA
import android.os.Build
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat

internal class AndroidNfcDiscovery(
    private val activity: Activity,
    private val callback: NfcAdapter.ReaderCallback,
    private val onAdapterStateChanged: () -> Unit
) {
    private val session = NfcDiscoverySession()
    private var registered = false
    private val stateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != NfcAdapter.ACTION_ADAPTER_STATE_CHANGED) return
            when (intent.getIntExtra(NfcAdapter.EXTRA_ADAPTER_STATE, NfcAdapter.STATE_TURNING_OFF)) {
                NfcAdapter.STATE_ON, NfcAdapter.STATE_OFF -> onAdapterStateChanged()
            }
        }
    }

    fun watchAdapter() {
        if (registered) return
        try {
            ContextCompat.registerReceiver(
                activity, stateReceiver, IntentFilter(NfcAdapter.ACTION_ADAPTER_STATE_CHANGED),
                ContextCompat.RECEIVER_EXPORTED
            )
            registered = true
        } catch (_: RuntimeException) {
            // 系统不提供状态广播时，仍在 onResume 重新检查。
        }
    }

    fun restart(
        preferForegroundDispatch: Boolean,
        config: NfcCompatibilityConfig,
        checkNdef: Boolean = false
    ): NfcDiscoveryStatus {
        return session.restart(preferForegroundDispatch) {
            NfcAdapter.getDefaultAdapter(activity)?.let { Adapter(it, config, checkNdef) }
        }
    }

    fun stop() {
        session.stop()
        if (registered) {
            registered = false
            activity.unregisterReceiver(stateReceiver)
        }
    }

    private inner class Adapter(
        val adapter: NfcAdapter,
        val config: NfcCompatibilityConfig,
        val checkNdef: Boolean
    ) : NfcDiscoveryDriver {
        override val enabled get() = adapter.isEnabled

        override fun enable(delivery: NfcDelivery) {
            when (delivery) {
                NfcDelivery.READER -> {
                    var flags = NfcAdapter.FLAG_READER_NO_PLATFORM_SOUNDS or NfcAdapter.FLAG_READER_NFC_A
                    if (!checkNdef) flags = flags or NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK
                    if (!config.forceNfcAOnly) {
                        flags = flags or NfcAdapter.FLAG_READER_NFC_B or
                            NfcAdapter.FLAG_READER_NFC_F or NfcAdapter.FLAG_READER_NFC_V
                    }
                    val extras = Bundle().apply {
                        putInt(NfcAdapter.EXTRA_READER_PRESENCE_CHECK_DELAY, config.presenceCheckDelayMs)
                    }
                    adapter.enableReaderMode(activity, callback, flags, extras)
                }
                NfcDelivery.FOREGROUND_DISPATCH -> {
                    // 系统需要填入 EXTRA_TAG。限定到本 Activity，技术列表与 nfc_tech_filter.xml 一致。
                    val intent = Intent(activity, activity.javaClass).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    val mutable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
                    val pendingIntent = PendingIntent.getActivity(activity, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or mutable)
                    val techs = arrayOf(arrayOf(NfcA::class.java.name), arrayOf(MifareClassic::class.java.name))
                    adapter.enableForegroundDispatch(activity, pendingIntent, null, techs)
                }
            }
        }

        override fun disable(delivery: NfcDelivery) {
            when (delivery) {
                NfcDelivery.READER -> adapter.disableReaderMode(activity)
                NfcDelivery.FOREGROUND_DISPATCH -> adapter.disableForegroundDispatch(activity)
            }
        }
    }
}

/** 冷启动和 singleTop 分发使用同一个入口，避免恢复前台时重放旧标签。 */
internal fun Intent.consumeNfcTag(): Tag? {
    when (action) {
        NfcAdapter.ACTION_TECH_DISCOVERED, NfcAdapter.ACTION_TAG_DISCOVERED,
        NfcAdapter.ACTION_NDEF_DISCOVERED -> Unit
        else -> return null
    }
    return try {
        IntentCompat.getParcelableExtra(this, NfcAdapter.EXTRA_TAG, Tag::class.java)
            ?.also { removeExtra(NfcAdapter.EXTRA_TAG) }
    } catch (_: RuntimeException) {
        null
    }
}
