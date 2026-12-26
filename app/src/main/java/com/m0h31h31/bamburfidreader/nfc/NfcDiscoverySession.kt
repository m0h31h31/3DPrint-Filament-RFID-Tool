package com.m0h31h31.bamburfidreader.nfc

internal enum class NfcDelivery { READER, FOREGROUND_DISPATCH }

internal enum class NfcDiscoveryStatus(val available: Boolean) {
    NO_ADAPTER(false), DISABLED(false), UNAVAILABLE(false),
    READY(true), FALLBACK_DISPATCH(true), FALLBACK_READER(true)
}

internal interface NfcDiscoveryDriver {
    val enabled: Boolean
    fun enable(delivery: NfcDelivery)
    fun disable(delivery: NfcDelivery)
}

/** Activity 主线程持有。每次回到前台重新获取适配器，临时回退不覆盖用户偏好。 */
internal class NfcDiscoverySession {
    private var active: Pair<NfcDiscoveryDriver, NfcDelivery>? = null

    fun restart(
        preferForegroundDispatch: Boolean,
        acquire: () -> NfcDiscoveryDriver?
    ): NfcDiscoveryStatus {
        stop()
        val driver = try {
            val adapter = acquire() ?: return NfcDiscoveryStatus.NO_ADAPTER
            if (!adapter.enabled) return NfcDiscoveryStatus.DISABLED
            adapter
        } catch (_: RuntimeException) {
            return NfcDiscoveryStatus.UNAVAILABLE
        }

        val preferred = if (preferForegroundDispatch) NfcDelivery.FOREGROUND_DISPATCH else NfcDelivery.READER
        val fallback = if (preferForegroundDispatch) NfcDelivery.READER else NfcDelivery.FOREGROUND_DISPATCH
        for (delivery in listOf(preferred, fallback)) {
            try {
                driver.enable(delivery)
                active = driver to delivery
                return when {
                    delivery == preferred -> NfcDiscoveryStatus.READY
                    delivery == NfcDelivery.FOREGROUND_DISPATCH -> NfcDiscoveryStatus.FALLBACK_DISPATCH
                    else -> NfcDiscoveryStatus.FALLBACK_READER
                }
            } catch (_: RuntimeException) {
                // 部分系统先注册再抛出异常。先清理残留回调，再试另一种方式。
                disableSafely(driver, delivery)
            }
        }
        return NfcDiscoveryStatus.UNAVAILABLE
    }

    fun stop() {
        val (driver, delivery) = active ?: return
        active = null
        disableSafely(driver, delivery)
    }

    private fun disableSafely(driver: NfcDiscoveryDriver, delivery: NfcDelivery) {
        try {
            driver.disable(delivery)
        } catch (_: RuntimeException) {
            // NFC 服务可能已关闭或重启。
        }
    }
}
