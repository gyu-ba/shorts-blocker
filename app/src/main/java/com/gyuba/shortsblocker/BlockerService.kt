package com.gyuba.shortsblocker

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class BlockerService : AccessibilityService() {
    private lateinit var settings: Settings
    private val policies = mutableMapOf<String, BlockPolicy>()
    private val handler = Handler(Looper.getMainLooper())
    private val recheck = Runnable { check() }
    private var pending = false
    private var lastCheckAt = 0L

    override fun onServiceConnected() {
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
        val root = rootInActiveWindow ?: return
        val pkg = root.packageName?.toString() ?: return
        if (pkg !in ScreenIds.shortForm) return

        val screen = classify(root, pkg)
        if (settings.debug) DebugLog.screen(pkg, screen, collectIds(root))
        if (!settings.enabled(pkg)) return

        val action = policyFor(pkg).onScreen(screen, settings.dmMode, now)
        when (action) {
            Action.NONE -> return
            Action.BACK -> performGlobalAction(GLOBAL_ACTION_BACK)
            Action.HOME -> performGlobalAction(GLOBAL_ACTION_HOME)
        }
        if (settings.debug) DebugLog.add("차단: $action")
        schedule(BlockPolicy.THROTTLE_MS + 50)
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
        super.onDestroy()
    }

    private companion object {
        const val CHECK_INTERVAL_MS = 200L
        const val MAX_DEBUG_NODES = 600
    }
}
