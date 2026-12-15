package com.m0h31h31.bamburfidreader.ui.screens

import android.content.Context
import android.content.res.Resources
import android.database.sqlite.SQLiteException
import androidx.annotation.StringRes
import androidx.compose.runtime.mutableStateOf
import com.m0h31h31.bamburfidreader.R
import com.m0h31h31.bamburfidreader.cloud.BambuCloudFilament
import com.m0h31h31.bamburfidreader.cloud.BambuCloudFilamentCatalog
import com.m0h31h31.bamburfidreader.cloud.BambuCloudFilamentCatalogInfo
import com.m0h31h31.bamburfidreader.cloud.BambuCloudFilamentResult
import com.m0h31h31.bamburfidreader.cloud.BambuCloudPrinter
import com.m0h31h31.bamburfidreader.cloud.BambuCloudPrinterResult
import com.m0h31h31.bamburfidreader.cloud.BambuCloudRepository
import com.m0h31h31.bamburfidreader.cloud.BambuCloudRepositoryResult
import com.m0h31h31.bamburfidreader.cloud.BambuCloudSession
import com.m0h31h31.bamburfidreader.cloud.BambuMqttConnectionState
import com.m0h31h31.bamburfidreader.cloud.BambuMqttRealtimeClient
import com.m0h31h31.bamburfidreader.cloud.BambuPrinterRealtimeStatus
import com.m0h31h31.bamburfidreader.logging.logDebug
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

// 仅保留资源 ID 和参数，由当前页面按所选语言解析，避免后台回调持有旧界面的文案。
internal data class CloudMessage(@get:StringRes val id: Int, val argument: Any? = null) {
    fun resolve(resources: Resources): String = when (val value = argument) {
        null -> resources.getString(id)
        is CloudMessage -> resources.getString(id, value.resolve(resources))
        else -> resources.getString(id, value)
    }
}

/**
 * 进程级单例，持有 Bambu 云连接的会话、打印机/耗材数据以及 MQTT 实时客户端。
 *
 * 状态独立于 Compose 组合，因此离开"连接"页时不会断开 MQTT、不会销毁卡片；
 * 只有在用户主动退出登录或在配置页关闭"拓竹云连接"功能时才会断开。
 */
class BambuCloudController private constructor(appContext: Context) {

    val repository = BambuCloudRepository(appContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val sessionState = mutableStateOf<BambuCloudSession?>(null)
    internal val statusMessageState = mutableStateOf<CloudMessage?>(null)
    val printersState = mutableStateOf<List<BambuCloudPrinter>>(emptyList())
    val printersLoadingState = mutableStateOf(false)
    internal val printerStatusMessageState = mutableStateOf<CloudMessage?>(null)
    val realtimeStatusesState = mutableStateOf<Map<String, BambuPrinterRealtimeStatus>>(emptyMap())
    internal val mqttStatusMessageState = mutableStateOf<CloudMessage?>(null)
    val filamentsState = mutableStateOf<List<BambuCloudFilament>>(emptyList())
    val filamentCatalogInfoState = mutableStateOf<Map<Long, BambuCloudFilamentCatalogInfo>>(emptyMap())
    val filamentsLoadingState = mutableStateOf(false)
    val filamentsSyncingState = mutableStateOf(false)
    internal val filamentStatusMessageState = mutableStateOf<CloudMessage?>(null)

    private var mqttClient: BambuMqttRealtimeClient? = null
    private var mqttKey: String = ""
    private var loadedLocale: Locale? = null
    private var refreshJob: Job? = null
    private var filamentJob: Job? = null
    private var catalogJob: Job? = null

    /** 首次进入页面时加载一次会话与列表；再次进入不重复加载，保留已有卡片。 */
    fun ensureLoaded(context: Context) {
        val locale = context.resources.configuration.locales[0] ?: Locale.ENGLISH
        val previous = loadedLocale
        loadedLocale = locale
        if (previous != null) {
            // 切换语言时清除旧页面的临时登录提示，保留会话、列表和 MQTT 连接。
            if (previous != locale) statusMessageState.value = sessionMessage()
            return
        }
        sessionState.value = repository.loadSession()
        statusMessageState.value = sessionMessage()
        if (sessionState.value != null) refreshCloudLists(refreshAccount = true)
    }

    private fun sessionMessage() = CloudMessage(
        if (sessionState.value == null) R.string.cloud_status_not_logged_in else R.string.cloud_status_logged_in
    )

    // Keep list requests in the same scope as the retained data. A screen change
    // must not leave a half-loaded singleton with its loading flag set.
    private suspend fun refreshPrinters() {
        printersLoadingState.value = true
        printerStatusMessageState.value = CloudMessage(R.string.cloud_printers_loading)
        when (val result = repository.fetchPrinters()) {
            is BambuCloudPrinterResult.Success -> {
                printersState.value = result.printers
                printerStatusMessageState.value = if (result.printers.isEmpty()) {
                    CloudMessage(R.string.cloud_printers_empty)
                } else {
                    null
                }
            }
            is BambuCloudPrinterResult.Failure -> {
                printerStatusMessageState.value = CloudMessage(
                    R.string.cloud_printers_refresh_failed,
                    CloudMessage(result.reasonId)
                )
            }
        }
        printersLoadingState.value = false
    }

    fun refreshFilaments(@StringRes successMessage: Int? = null) {
        if (sessionState.value == null) return
        // An edit/delete can complete while a previous list request is in flight.
        filamentJob?.cancel()
        filamentJob = scope.launch {
            filamentsLoadingState.value = true
            filamentStatusMessageState.value = CloudMessage(R.string.cloud_filaments_loading)
            when (val result = repository.fetchFilaments(offset = 0, limit = 20)) {
                is BambuCloudFilamentResult.Success -> {
                    filamentsState.value = result.filaments
                    filamentStatusMessageState.value = when {
                        successMessage != null -> CloudMessage(successMessage)
                        result.filaments.isEmpty() -> CloudMessage(R.string.cloud_filaments_empty)
                        else -> null
                    }
                }
                is BambuCloudFilamentResult.Failure -> {
                    filamentStatusMessageState.value = CloudMessage(
                        R.string.cloud_filaments_refresh_failed,
                        CloudMessage(result.reasonId)
                    )
                }
            }
            filamentsLoadingState.value = false
        }
    }

    fun refreshCloudLists(refreshAccount: Boolean = false, reconnect: Boolean = false) {
        if (sessionState.value == null || refreshJob?.isActive == true || filamentJob?.isActive == true) return
        val previousClient = mqttClient
        refreshJob = scope.launch {
            if (refreshAccount) {
                val result = repository.refreshAccount()
                if (result is BambuCloudRepositoryResult.Success) sessionState.value = result.session
            }
            refreshPrinters()
            refreshFilaments()
            // Never reopen a client that was stopped while the request was running.
            if (reconnect && previousClient != null && mqttClient === previousClient) {
                shutdownRealtime()
                syncRealtime()
            }
        }
    }

    fun forceRefreshAll() = refreshCloudLists(refreshAccount = true, reconnect = true)

    /** 根据当前会话与打印机列表维护 MQTT 连接；key 不变时不重连，离开页面也不会断开。 */
    fun syncRealtime() {
        val session = sessionState.value
        val deviceIds = printersState.value.map { it.deviceId }.filter { it.isNotBlank() }
        val key = if (session == null) {
            ""
        } else {
            "${session.region.storedValue}:${session.account.uid}:${session.tokens.accessToken}:${deviceIds.joinToString("|")}"
        }
        if (key == mqttKey && (key.isBlank() || mqttClient != null)) return
        shutdownRealtime()
        if (session == null || deviceIds.isEmpty()) return
        mqttKey = key
        lateinit var client: BambuMqttRealtimeClient
        client = BambuMqttRealtimeClient(
            session = session,
            deviceIds = deviceIds,
            onStatus = { status ->
                scope.launch {
                    if (mqttClient !== client) return@launch
                    realtimeStatusesState.value = realtimeStatusesState.value + (
                        status.deviceId to mergeRealtimeStatus(
                            realtimeStatusesState.value[status.deviceId],
                            status
                        )
                    )
                }
            },
            onConnectionState = { state, _ ->
                scope.launch {
                    if (mqttClient !== client) return@launch
                    mqttStatusMessageState.value = when (state) {
                        BambuMqttConnectionState.DISCONNECTED -> null
                        BambuMqttConnectionState.CONNECTING ->
                            CloudMessage(R.string.cloud_mqtt_connecting)
                        BambuMqttConnectionState.CONNECTED ->
                            CloudMessage(R.string.cloud_mqtt_connected)
                        BambuMqttConnectionState.FAILED ->
                            CloudMessage(
                                R.string.cloud_mqtt_failed,
                                CloudMessage(R.string.cloud_error_network)
                            )
                    }
                }
            }
        )
        mqttClient = client
        try {
            client.start()
        } catch (e: Exception) {
            // Paho can throw before its asynchronous failure listener is installed.
            logDebug("MQTT startup failed: ${e.javaClass.simpleName}")
            client.stop()
            mqttStatusMessageState.value = CloudMessage(
                R.string.cloud_mqtt_failed,
                CloudMessage(R.string.cloud_error_network)
            )
        }
    }

    fun syncFilamentRemainingToLocal(syncer: suspend (List<BambuCloudFilament>) -> Int) {
        val filaments = filamentsState.value
        if (filaments.isEmpty() || filamentsSyncingState.value) return
        filamentsSyncingState.value = true
        filamentStatusMessageState.value = CloudMessage(R.string.cloud_filaments_syncing_remaining)
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { syncer(filaments) }
            }
            result.onSuccess { updatedCount ->
                filamentStatusMessageState.value = if (updatedCount > 0) {
                    CloudMessage(R.string.cloud_filaments_sync_remaining_success, updatedCount)
                } else {
                    CloudMessage(R.string.cloud_filaments_sync_remaining_no_match)
                }
            }.onFailure {
                filamentStatusMessageState.value = CloudMessage(
                    R.string.cloud_filaments_sync_remaining_failed,
                    CloudMessage(R.string.cloud_error_inventory)
                )
            }
            filamentsSyncingState.value = false
        }
    }

    fun recomputeCatalog(context: Context) {
        catalogJob?.cancel()
        val filaments = filamentsState.value
        val app = context.applicationContext
        val locale = context.resources.configuration.locales[0] ?: Locale.ENGLISH
        filamentCatalogInfoState.value = emptyMap()
        if (filaments.isEmpty()) return
        catalogJob = scope.launch {
            try {
                val info = withContext(Dispatchers.IO) {
                    BambuCloudFilamentCatalog.lookupAll(app, filaments, locale)
                }
                if (filamentsState.value === filaments) filamentCatalogInfoState.value = info
            } catch (e: SQLiteException) {
                // A missing/unavailable local dictionary must not prevent viewing cloud data.
                logDebug("Cloud filament catalog unavailable: ${e.javaClass.simpleName}")
            }
        }
    }

    fun logout() {
        scope.coroutineContext.cancelChildren()
        repository.logout()
        shutdownRealtime()
        sessionState.value = null
        printersLoadingState.value = false
        filamentsLoadingState.value = false
        printersState.value = emptyList()
        filamentsState.value = emptyList()
        filamentCatalogInfoState.value = emptyMap()
        printerStatusMessageState.value = null
        filamentStatusMessageState.value = null
        filamentsSyncingState.value = false
        statusMessageState.value = CloudMessage(R.string.cloud_status_logged_out)
    }

    /** 关闭"拓竹云连接"功能时调用：断开实时连接，但保留登录态，便于再次开启快速恢复。 */
    fun shutdownRealtime() {
        val client = mqttClient
        mqttClient = null
        mqttKey = ""
        client?.stop()
        realtimeStatusesState.value = emptyMap()
        mqttStatusMessageState.value = null
    }

    companion object {
        @Volatile
        private var instance: BambuCloudController? = null

        fun get(context: Context): BambuCloudController =
            instance ?: synchronized(this) {
                instance ?: BambuCloudController(context.applicationContext).also { instance = it }
            }
    }
}
