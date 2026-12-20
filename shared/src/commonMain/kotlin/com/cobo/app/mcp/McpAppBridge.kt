package com.cobo.app.mcp

import com.cobo.app.platform.SynchronizedMap
import com.cobo.app.platform.currentTimeMillis
import com.cobo.app.platform.formatEpochMillis
import com.cobo.app.ui.NavState
import com.cobo.app.ui.Route
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.concurrent.Volatile

/**
 * MCP 与正在运行的 UI（[NavState]）以及点赞诊断事件环之间的轻量桥接层。
 * 所有 UI 导航都在主线程执行；事件环只保留脱敏文本，绝不记录 Cookie/Token。
 */
object McpAppBridge {
    @Volatile
    private var activeNav: NavState? = null

    private const val MAX_LIKE_EVENTS = 30
    private val likeEvents = SynchronizedMap<Int, String>()

    @Volatile
    private var likeEventSeq: Int = 0

    fun attachNav(nav: NavState) {
        activeNav = nav
    }

    fun detachNav(nav: NavState) {
        if (activeNav === nav) {
            activeNav = null
        }
    }

    fun recordLikeEvent(summary: String) {
        val clean = summary.trim()
        if (clean.isEmpty()) return
        val ts = formatEpochMillis(currentTimeMillis(), "HH:mm:ss")
        val seq = ++likeEventSeq
        likeEvents[seq] = "$ts  $clean"
        val minKeep = seq - MAX_LIKE_EVENTS
        if (minKeep > 0) {
            likeEvents.remove(minKeep)
        }
    }

    fun recentLikeEvents(): List<String> =
        likeEvents.toMap().entries
            .sortedByDescending { it.key }
            .take(MAX_LIKE_EVENTS)
            .map { it.value }

    suspend fun currentNavSummary(): String = withContext(Dispatchers.Main) {
        val nav = activeNav ?: return@withContext "UI 尚未挂载（后台运行中）"
        val tabLabel = when (nav.mainTab) {
            0 -> "消息(0)"
            1 -> "微博(1)"
            2 -> "我(2)"
            else -> "tab(${nav.mainTab})"
        }
        val stackDesc = nav.stack.joinToString(" -> ") { formatRoute(it.route) }
        "底栏=$tabLabel · 路由栈=[$stackDesc]"
    }

    suspend fun selectMainTab(tab: Int): Boolean = withContext(Dispatchers.Main) {
        val nav = activeNav ?: return@withContext false
        nav.reset(Route.Main)
        nav.setTab(tab.coerceIn(0, 2))
        true
    }

    suspend fun pushRoute(route: Route): Boolean = withContext(Dispatchers.Main) {
        val nav = activeNav ?: return@withContext false
        if (route is Route.Main) {
            nav.reset(Route.Main)
        } else {
            nav.pushUnique(route) { a, b -> a == b }
        }
        true
    }

    suspend fun goBack(): String = withContext(Dispatchers.Main) {
        val nav = activeNav ?: return@withContext "UI 尚未挂载"
        if (nav.stack.size <= 1) {
            "已在根页面，无法继续返回"
        } else {
            nav.popImmediate()
            "已返回上一页（当前：${nav.stack.lastOrNull()?.route?.let(::formatRoute) ?: "Main"}）"
        }
    }

    private fun formatRoute(route: Route): String = when (route) {
        is Route.Main -> "Main"
        is Route.Detail -> "Detail(id=${route.id})"
        is Route.Profile -> "Profile(uid=${route.uid ?: "self"})"
        is Route.Chat -> if (route.gid.isNotBlank()) "Chat(gid=${route.gid})" else "Chat(uid=${route.uid})"
        is Route.Messages -> "Messages(${route.initialTab.name})"
        is Route.Notifications -> "Notifications(${route.initialTab.name})"
        is Route.Topic -> "Topic(${route.name})"
        is Route.Settings -> "Settings"
        is Route.McpSettings -> "McpSettings"
        is Route.Accounts -> "Accounts"
        is Route.Favorites -> "Favorites"
        else -> route::class.simpleName ?: "Route"
    }
}
