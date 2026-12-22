package com.gyuba.shortsblocker

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.DisplayMetrics
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class BlockerService : AccessibilityService() {
    private lateinit var settings: Settings
    private val policies = mutableMapOf<String, BlockPolicy>()
    private val handler = Handler(Looper.getMainLooper())
    private val recheck = Runnable { check() }
    private var pending = false
    private var lastCheckAt = 0L
    private var lastTargetAt = -AWAY_WATCH_MS
    private var lastTab: Rect? = null
    private lateinit var cover: TabCover

    override fun onServiceConnected() {
        cover = TabCover(this)
        settings = Settings(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (!::settings.isInitialized) return
        if (event.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED) onScroll(event)

        // 영상 재생 중에는 이벤트가 쏟아지므로 확인 횟수를 제한한다. 마지막 이벤트는 놓치지 않는다.
        val wait = lastCheckAt + CHECK_INTERVAL_MS - SystemClock.uptimeMillis()
        if (wait <= 0) check()
        else if (!pending) schedule(wait)
    }

    private fun onScroll(event: AccessibilityEvent) {
        val pkg = event.packageName?.toString() ?: return
        val source = event.source ?: return
        val id = source.viewIdResourceName?.substringAfter(":id/")
        if (id !in ScreenIds.shortForm[pkg].orEmpty()) return
        val bounds = Rect().also(source::getBoundsInScreen)
        policyFor(pkg).onPagerScroll(
            event.fromIndex, event.scrollDeltaY, bounds.height(), SystemClock.uptimeMillis(),
        )
        if (settings.debug) DebugLog.add("스크롤 $id index=${event.fromIndex} dy=${event.scrollDeltaY}")
    }

    private fun check() {
        handler.removeCallbacks(recheck)
        pending = false
        val now = SystemClock.uptimeMillis()
        lastCheckAt = now
        val root = rootInActiveWindow
        val pkg = root?.packageName?.toString()
        if (root == null || pkg == null || pkg !in ScreenIds.shortForm) {
            // 다른 앱의 이벤트는 받지 않으므로, 알림창을 닫고 돌아오는 경우를 위해 잠시 더 확인한다.
            cover.hide()
            if (now - lastTargetAt < AWAY_WATCH_MS) schedule(AWAY_INTERVAL_MS)
            return
        }
        lastTargetAt = now

        updateCover(root, pkg)
        val blocked = blockIfNeeded(root, pkg, now)
        // 앱을 나가면 이벤트가 오지 않으므로, 가림막이 떠 있는 동안에는 직접 확인해서 치운다.
        if (cover.isShown) schedule(COVER_INTERVAL_MS)
        else if (blocked) schedule(BlockPolicy.THROTTLE_MS + 50)
        else schedule(AWAY_INTERVAL_MS)
    }

    private fun blockIfNeeded(root: AccessibilityNodeInfo, pkg: String, now: Long): Boolean {
        val screen = classify(root, pkg)
        if (settings.debug) DebugLog.screen(pkg, screen, collectIds(root))
        if (!settings.enabled(pkg)) return false

        val action = policyFor(pkg).onScreen(screen, settings.dmMode, now)
        when (action) {
            Action.NONE -> return false
            Action.BACK -> performGlobalAction(GLOBAL_ACTION_BACK)
            Action.HOME -> performGlobalAction(GLOBAL_ACTION_HOME)
        }
        if (settings.debug) DebugLog.add("차단: $action")
        return true
    }

    private fun updateCover(root: AccessibilityNodeInfo, pkg: String) {
        val bounds = if (settings.hidesTab(pkg)) findTab(root, pkg) else null
        if (bounds == null) cover.hide()
        else cover.show(bounds, cover.colorFor(pkg, settings.coverColor))
        if (settings.debug && bounds != lastTab) DebugLog.add("탭 위치: ${bounds ?: "못 찾음"}")
        lastTab = bounds
    }

    private fun findTab(root: AccessibilityNodeInfo, pkg: String): Rect? {
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        getSystemService(WindowManager::class.java).defaultDisplay.getRealMetrics(metrics)

        fun tabBounds(node: AccessibilityNodeInfo): Rect? {
            if (!node.isVisibleToUser) return null
            val r = Rect().also(node::getBoundsInScreen)
            return r.takeIf {
                TabRules.isTabArea(it.top, it.width(), it.height(), metrics.widthPixels, metrics.heightPixels)
            }
        }

        ScreenIds.tab[pkg].orEmpty().forEach { id ->
            root.findAccessibilityNodeInfosByViewId("$pkg:id/$id")
                .firstNotNullOfOrNull(::tabBounds)?.let { return it }
        }
        ScreenIds.tabNames[pkg].orEmpty().forEach { name ->
            root.findAccessibilityNodeInfosByText(name)
                .filter { TabRules.isLabel(it.text) || TabRules.isLabel(it.contentDescription) }
                .forEach { node ->
                    // 글자만이 아니라 아이콘까지 덮도록 탭 크기인 가장 바깥 요소를 고른다.
                    var best = tabBounds(node) ?: return@forEach
                    var parent = node.parent
                    while (parent != null) {
                        best = tabBounds(parent) ?: break
                        parent = parent.parent
                    }
                    return best
                }
        }
        return null
    }

    private fun schedule(delay: Long) {
        handler.removeCallbacks(recheck)
        pending = true
        handler.postDelayed(recheck, delay)
    }

    private fun classify(root: AccessibilityNodeInfo, pkg: String): Screen = when {
        anyVisible(root, pkg, ScreenIds.shortForm, fullScreen = true) -> Screen.SHORT_FORM
        anyVisible(root, pkg, ScreenIds.dmThread) -> Screen.DM_THREAD
        anyVisible(root, pkg, ScreenIds.other) -> Screen.OTHER
        else -> Screen.UNKNOWN
    }

    private fun anyVisible(
        root: AccessibilityNodeInfo,
        pkg: String,
        ids: Map<String, List<String>>,
        fullScreen: Boolean = false,
    ): Boolean {
        val screen = Rect().also(root::getBoundsInScreen)
        return ids[pkg].orEmpty().any { id ->
            root.findAccessibilityNodeInfosByViewId("$pkg:id/$id").any { node ->
                // 피드 안의 작은 미리보기는 제외하고 화면을 절반 넘게 차지할 때만 인정한다.
                node.isVisibleToUser && (!fullScreen || Rect().let {
                    node.getBoundsInScreen(it)
                    it.height() > screen.height() / 2 && it.width() > screen.width() / 2
                })
            }
        }
    }

    private fun collectIds(root: AccessibilityNodeInfo): Set<String> {
        val ids = linkedSetOf<String>()
        val queue = ArrayDeque(listOf(root))
        var visited = 0
        while (queue.isNotEmpty() && visited++ < MAX_DEBUG_NODES) {
            val node = queue.removeFirst()
            if (node.isVisibleToUser) node.viewIdResourceName?.let { ids += it.substringAfter(":id/") }
            for (i in 0 until node.childCount) node.getChild(i)?.let(queue::addLast)
        }
        return ids
    }

    private fun policyFor(pkg: String) = policies.getOrPut(pkg) { BlockPolicy() }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        if (::cover.isInitialized) cover.hide()
        super.onDestroy()
    }

    private companion object {
        const val CHECK_INTERVAL_MS = 200L
        const val COVER_INTERVAL_MS = 250L
        const val AWAY_INTERVAL_MS = 500L
        const val AWAY_WATCH_MS = 30_000L
        const val MAX_DEBUG_NODES = 600
    }
}
