package com.gyuba.shortsblocker

import kotlin.math.abs

enum class Screen { SHORT_FORM, DM_THREAD, OTHER, UNKNOWN }

enum class DmMode { BLOCK_ALL, ONLY_RECEIVED, ALLOW_ALL }

enum class Action { NONE, BACK, HOME }

/** 안드로이드에 의존하지 않는 판단 로직. 시간은 밀리초로 받는다. */
class BlockPolicy {
    private var openedFromDm = false
    private var inShortForm = false
    private var swiped = false
    private var enteredAt = 0L
    private var firstIndex = -1
    private var scrolled = 0
    private var lastActionAt = -THROTTLE_MS
    private var attempts = 0

    fun onScreen(screen: Screen, dmMode: DmMode, now: Long): Action {
        when (screen) {
            Screen.DM_THREAD -> { leave(); openedFromDm = true }
            Screen.OTHER -> { leave(); openedFromDm = false }
            // 댓글 창처럼 정체를 모르는 화면에서는 상태를 유지한다.
            Screen.UNKNOWN -> Unit
            Screen.SHORT_FORM -> {
                if (!inShortForm) {
                    inShortForm = true
                    enteredAt = now
                }
                if (!allowed(dmMode)) return block(now)
            }
        }
        return Action.NONE
    }

    /** 릴스 목록이 스크롤됐을 때. index 를 모르면 -1. */
    fun onPagerScroll(index: Int, deltaY: Int, pageHeight: Int, now: Long) {
        if (!inShortForm) return
        if (index >= 0) {
            if (firstIndex < 0) firstIndex = index
            else if (index != firstIndex) swiped = true
        } else if (now - enteredAt > SETTLE_MS && pageHeight > 0) {
            scrolled += deltaY
            if (abs(scrolled) > pageHeight / 2) swiped = true
        }
    }

    private fun allowed(mode: DmMode) = openedFromDm && when (mode) {
        DmMode.BLOCK_ALL -> false
        DmMode.ONLY_RECEIVED -> !swiped
        DmMode.ALLOW_ALL -> true
    }

    private fun block(now: Long): Action {
        if (now - lastActionAt < THROTTLE_MS) return Action.NONE
        lastActionAt = now
        attempts++
        // 뒤로 가기가 계속 안 먹히면 홈 화면으로 내보낸다.
        if (attempts > MAX_BACK) {
            attempts = 0
            return Action.HOME
        }
        return Action.BACK
    }

    private fun leave() {
        inShortForm = false
        swiped = false
        firstIndex = -1
        scrolled = 0
        attempts = 0
    }

    companion object {
        const val THROTTLE_MS = 700L
        const val SETTLE_MS = 800L
        const val MAX_BACK = 3
    }
}
