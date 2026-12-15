package com.m0h31h31.bamburfidreader.cost

import android.content.Context
import com.m0h31h31.bamburfidreader.R
import com.m0h31h31.bamburfidreader.withAppLanguage
import androidx.compose.runtime.mutableStateOf
import com.m0h31h31.bamburfidreader.cloud.BambuCloudTaskResult
import com.m0h31h31.bamburfidreader.data.FilamentDbHelper
import com.m0h31h31.bamburfidreader.logging.logDebug
import com.m0h31h31.bamburfidreader.ui.screens.BambuCloudController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** 把任务按订单聚合;order_id 为空的任务各自成一单。 */
fun buildOrderViews(tasks: List<PrintTaskRow>, orders: List<PrintOrder>): List<OrderView> {
    val byOrder = tasks.filter { it.orderId != null }.groupBy { it.orderId!! }
    val orderViews = orders.mapNotNull { order ->
        val members = byOrder[order.id] ?: return@mapNotNull null
        OrderView(order.id, order.name.ifBlank { "#${order.id}" }, members, order.actualChargeCents)
    }
    val standalone = tasks.filter { it.orderId == null }
        .map { OrderView(null, it.title, listOf(it), 0L) }
    // 订单与单任务统一按时间(订单取其最新任务的开始时间)倒序排,合并订单不再单独置顶
    return (orderViews + standalone)
        .sortedByDescending { ov -> ov.tasks.maxOfOrNull { it.startTimeMillis } ?: 0L }
}

fun isFirstCostSync(lastSyncAt: String?): Boolean = lastSyncAt.isNullOrBlank()

/**
 * 费用模块进程级单例:持有配置/耗材价/任务/订单状态,负责从云端同步打印历史并落库。
 * 复用 [BambuCloudController] 的 repository 拉取数据。
 */
class CostController private constructor(appContext: Context) {

    private val app = appContext
    private val dao = CostDao(FilamentDbHelper(appContext))
    private val cloud = BambuCloudController.get(appContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val configState = mutableStateOf(CostConfig.DEFAULT)
    val pricesState = mutableStateOf<List<MaterialPrice>>(emptyList())
    val tasksState = mutableStateOf<List<PrintTaskRow>>(emptyList())
    val ordersState = mutableStateOf<List<PrintOrder>>(emptyList())
    val showHiddenState = mutableStateOf(false)
    val syncingState = mutableStateOf(false)
    val readyState = mutableStateOf(false)
    val statusMessageState = mutableStateOf("")

    private var priceMap: Map<String, Long> = emptyMap()
    private var loaded = false
    private var snapshotRevision = -1L
    private val edits = Mutex()
    private var statusLocale: java.util.Locale? = null

    fun ensureLoaded() {
        val locale = app.withAppLanguage().resources.configuration.locales[0]
        if (locale != statusLocale) {
            statusLocale = locale
            statusMessageState.value = ""
        }
        if (loaded) return
        loaded = true
        change(initialize = true) { MaterialPriceSeeder.seedIfEmpty(app, dao) }
    }

    fun isLoggedIn(): Boolean = cloud.repository.loadSession() != null

    private fun checkRevision(revision: Long) {
        if (revision != databaseRevision) throw CancellationException("Database restored")
    }

    // Only local work owns this lock. A slow cover download must not block database restore.
    private fun <T> withDatabase(revision: Long, action: () -> T): T = synchronized(databaseLock) {
        checkRevision(revision)
        action()
    }

    private fun change(initialize: Boolean = false, action: () -> Unit) {
        val revision = if (initialize) databaseRevision else snapshotRevision
        scope.launch {
            try {
                reloadFromDb(revision, action)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (revision != databaseRevision) return@launch
                if (initialize) loaded = false
                logDebug("Cost database operation failed: ${e.message}")
                statusMessageState.value = app.withAppLanguage().getString(
                    if (e is android.database.sqlite.SQLiteFullException) R.string.failure_storage_full
                    else R.string.failure_database
                )
            }
        }
    }

    // Serialize edits and publication of their snapshots so a previous reload cannot
    // replace a newer config, price map, order or task list.
    private suspend fun reloadFromDb(revision: Long, change: (() -> Unit)? = null) = edits.withLock {
        val (config, prices, tasks, orders) = withContext(Dispatchers.IO) {
            withDatabase(revision) {
                if (change != null) dao.transaction(change)
                Quad(dao.loadConfig(), dao.loadMaterialPrices(), dao.loadTasks(), dao.loadOrders())
            }
        }
        checkRevision(revision)
        priceMap = prices.associate { it.filaId to it.pricePerGCents }
        configState.value = config
        pricesState.value = prices
        tasksState.value = tasks
        ordersState.value = orders
        snapshotRevision = revision
        readyState.value = true
    }

    /** 列表视图:showHidden 时只显示隐藏任务,否则只显示未隐藏任务。 */
    fun orderViews(): List<OrderView> {
        val src = tasksState.value.filter { if (showHiddenState.value) it.hidden else !it.hidden }
        return buildOrderViews(src, ordersState.value)
    }

    /** 统计始终排除隐藏任务。 */
    fun stats(): CostStats =
        CostCalculator.computeStats(buildOrderViews(tasksState.value.filter { !it.hidden }, ordersState.value))

    fun hiddenCount(): Int = tasksState.value.count { it.hidden }

    fun toggleShowHidden() {
        showHiddenState.value = !showHiddenState.value
    }

    fun restoreTasks(taskIds: List<Long>) {
        if (taskIds.isEmpty()) return
        change { dao.setTasksHidden(taskIds, false) }
    }

    private fun priceOf(filaId: String): Long =
        priceMap[filaId] ?: configState.value.defaultPricePerGCents

    /** 公开:某耗材每克价(分),用于明细展示。 */
    fun priceFor(filaId: String): Long = priceOf(filaId)

    /** 公开:单条任务的成本拆解,用于明细弹窗。 */
    fun breakdownOf(task: PrintTaskRow): CostBreakdown = CostCalculator.computeTaskCost(
        materials = task.materials,
        fallbackWeightGrams = task.weightGrams,
        costTimeSeconds = task.costTimeSeconds,
        deviceModel = task.deviceModel,
        repetitions = task.repetitions,
        config = configState.value,
        priceOf = ::priceOf
    )

    private fun costOf(task: PrintTaskRow, config: CostConfig, prices: Map<String, Long>): Long =
        CostCalculator.computeTaskCost(
            materials = task.materials,
            fallbackWeightGrams = task.weightGrams,
            costTimeSeconds = task.costTimeSeconds,
            deviceModel = task.deviceModel,
            repetitions = task.repetitions,
            config = config,
            priceOf = { prices[it] ?: config.defaultPricePerGCents }
        ).totalCents

    /** 从云端分页同步全部打印历史。 */
    fun sync() {
        if (syncingState.value || snapshotRevision != databaseRevision) return
        val session = cloud.repository.loadSession()
        if (session == null) {
            statusMessageState.value = app.withAppLanguage().getString(R.string.cost_need_login)
            return
        }
        val revision = snapshotRevision
        syncingState.value = true
        scope.launch {
            try {
                val first = withContext(Dispatchers.IO) {
                    withDatabase(revision) { isFirstCostSync(dao.getMeta(CostDao.KEY_LAST_SYNC)) }
                }
                checkRevision(revision)
                statusMessageState.value = app.withAppLanguage().getString(
                    if (first) R.string.cost_syncing_first_time else R.string.cost_syncing
                )
                val count = try {
                    syncAllPages(revision) {
                        val current = cloud.repository.loadSession()
                        if (current == null || current.account.uid != session.account.uid || current.region != session.region) {
                            throw SyncFailure(R.string.cloud_error_sign_in, "Cost sync session changed")
                        }
                    }
                } finally {
                    // Keep previously committed pages visible even if a later request failed.
                    reloadFromDb(revision)
                }
                statusMessageState.value = app.withAppLanguage().getString(R.string.cost_sync_done, count)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (revision != databaseRevision) return@launch
                logDebug("Cost sync failed: ${e.message}")
                val context = app.withAppLanguage()
                val reason = when (e) {
                    is SyncFailure -> e.reasonId
                    is android.database.sqlite.SQLiteFullException -> R.string.failure_storage_full
                    is android.database.sqlite.SQLiteException -> R.string.failure_database
                    is java.io.IOException -> R.string.cloud_error_network
                    else -> R.string.cloud_error_retry
                }
                statusMessageState.value = context.getString(R.string.cost_sync_failed, context.getString(reason))
            } finally {
                if (revision == databaseRevision) syncingState.value = false
            }
        }
    }

    private class SyncFailure(@get:androidx.annotation.StringRes val reasonId: Int, message: String) :
        Exception(message)

    private suspend fun syncAllPages(revision: Long, checkAccount: () -> Unit): Int = withContext(Dispatchers.IO) {
        val limit = 50
        var offset = 0
        var total = Int.MAX_VALUE
        var synced = 0
        val coverDir = File(app.cacheDir, "cost_covers").apply { mkdirs() }
        while (offset < total) {
            checkRevision(revision)
            checkAccount()
            val page = when (val r = cloud.repository.fetchTasks(offset = offset, limit = limit, status = 0)) {
                is BambuCloudTaskResult.Success -> r.page
                is BambuCloudTaskResult.Failure -> throw SyncFailure(r.reasonId, r.message)
            }
            checkAccount()
            total = page.total
            if (page.tasks.isEmpty()) break
            val rows = page.tasks.map { task ->
                checkRevision(revision)
                val existing = File(coverDir, "${task.id}.img")
                if (existing.length() == 0L && task.coverUrl.isNotBlank()) {
                    runCatching { downloadTo(task.coverUrl, existing) }
                }
                PrintTaskRow(
                    id = task.id,
                    title = task.title,
                    coverPath = if (existing.length() > 0L) existing.absolutePath else "",
                    deviceModel = task.deviceModel,
                    deviceName = task.deviceName,
                    weightGrams = task.weightGrams,
                    costTimeSeconds = task.costTimeSeconds,
                    startTimeMillis = task.startTimeMillis,
                    status = task.status,
                    failedType = task.failedType,
                    repetitions = task.repetitions,
                    materials = task.materials,
                    computedCostCents = 0L,
                    orderId = null // upsertTask 保留库内已有 order_id
                )
            }
            withDatabase(revision) {
                checkAccount()
                dao.transaction {
                    val config = dao.loadConfig()
                    val prices = dao.priceMap()
                    for (row in rows) {
                        dao.upsertTask(row.copy(computedCostCents = costOf(row, config, prices)))
                    }
                }
            }
            synced += rows.size
            offset += limit
        }
        withDatabase(revision) {
            checkAccount()
            dao.setMeta(CostDao.KEY_LAST_SYNC, System.currentTimeMillis().toString())
        }
        synced
    }

    private fun downloadTo(urlStr: String, dest: File) {
        val conn = URL(urlStr).openConnection() as HttpURLConnection
        conn.connectTimeout = 10_000
        conn.readTimeout = 15_000
        try {
            if (conn.responseCode in 200..299) {
                val temp = File.createTempFile("cover_", ".tmp", dest.parentFile)
                try {
                    val bytes = conn.inputStream.use { input -> temp.outputStream().use { out -> input.copyTo(out) } }
                    val length = conn.contentLengthLong
                    if (bytes > 0 && (length < 0L || length == bytes)) temp.renameTo(dest)
                } finally {
                    temp.delete()
                }
            }
        } finally {
            conn.disconnect()
        }
    }

    /** 配置与价格必须和重新计算的历史成本在同一事务里提交。 */
    private fun recomputeAllCosts(config: CostConfig) {
        val prices = dao.priceMap()
        for (task in dao.loadTasks()) {
            val cents = costOf(task, config, prices)
            if (cents != task.computedCostCents) dao.updateTaskCost(task.id, cents)
        }
    }

    fun saveConfig(config: CostConfig) = change {
        val previous = dao.loadConfig()
        dao.saveConfig(config)
        // Quote-only fields do not affect the cost of historical print jobs.
        val previousWithQuoteChanges = previous.copy(
            serviceFeeCents = config.serviceFeeCents,
            baseShippingCents = config.baseShippingCents,
            quoteMarkup = config.quoteMarkup,
            minOrderCents = config.minOrderCents,
            roundingCents = config.roundingCents,
            otherFees = previous.otherFees.filter { it.appliesToCost() }
        )
        if (previousWithQuoteChanges != config.copy(otherFees = config.otherFees.filter { it.appliesToCost() })) {
            recomputeAllCosts(config)
        }
    }

    fun setMaterialPrice(filaId: String, cents: Long) = change {
        dao.setMaterialPrice(filaId, cents)
        recomputeAllCosts(dao.loadConfig())
    }

    fun hideTasks(taskIds: List<Long>) {
        if (taskIds.isNotEmpty()) change { dao.setTasksHidden(taskIds, true) }
    }

    fun aggregateIntoOrder(taskIds: List<Long>) {
        if (taskIds.size >= 2) change { dao.createOrderWithTasks("", taskIds) }
    }

    fun mergeIntoTarget(sourceTaskIds: List<Long>, target: OrderView) {
        if (sourceTaskIds.isEmpty()) return
        change {
            val targetOrderId = target.orderId
            if (targetOrderId != null) {
                dao.setTasksOrder(sourceTaskIds, targetOrderId)
            } else {
                val targetTaskId = target.tasks.firstOrNull()?.id ?: return@change
                if (sourceTaskIds.contains(targetTaskId)) return@change
                dao.createOrderWithTasks("", listOf(targetTaskId) + sourceTaskIds)
            }
        }
    }

    fun setActualCharge(orderView: OrderView, cents: Long) = change {
        val orderId = orderView.orderId ?: run {
            val taskId = orderView.tasks.firstOrNull()?.id ?: return@change
            dao.createOrderWithTasks(orderView.name, listOf(taskId))
        }
        dao.setOrderCharge(orderId, cents)
    }

    fun detachTaskFromOrder(order: OrderView, taskId: Long) {
        val orderId = order.orderId ?: return
        change {
            if (order.tasks.size <= 2) {
                dao.deleteOrder(orderId)
            } else {
                dao.setTasksOrder(listOf(taskId), null)
            }
        }
    }

    fun dissolveOrder(orderId: Long) = change { dao.deleteOrder(orderId) }

    private data class Quad<A, B, C, D>(
        val component1: A,
        val component2: B,
        val component3: C,
        val component4: D
    )

    companion object {
        private val databaseLock = Any()
        @Volatile private var databaseRevision = 0L

        /** Called on an IO thread. Failed restores leave ongoing cost operations intact. */
        fun <T> withDatabaseRestore(restore: () -> T): T = synchronized(databaseLock) {
            val result = restore()
            databaseRevision++
            instance?.let { controller ->
                controller.scope.launch {
                    controller.syncingState.value = false
                    controller.statusMessageState.value = ""
                    controller.readyState.value = false
                    controller.tasksState.value = emptyList()
                    controller.ordersState.value = emptyList()
                    controller.pricesState.value = emptyList()
                    controller.configState.value = CostConfig.DEFAULT
                    controller.priceMap = emptyMap()
                    controller.loaded = false
                    controller.ensureLoaded()
                }
            }
            result
        }

        @Volatile
        private var instance: CostController? = null

        fun get(context: Context): CostController =
            instance ?: synchronized(this) {
                instance ?: CostController(context.applicationContext).also { instance = it }
            }
    }
}
