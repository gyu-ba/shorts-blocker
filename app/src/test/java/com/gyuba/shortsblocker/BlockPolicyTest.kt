package com.gyuba.shortsblocker

import org.junit.Assert.assertEquals
import org.junit.Test

class BlockPolicyTest {
    private val p = BlockPolicy()
    private val only = DmMode.ONLY_RECEIVED

    @Test fun blocksFromFeed() {
        p.onScreen(Screen.OTHER, only, 0)
        assertEquals(Action.BACK, p.onScreen(Screen.SHORT_FORM, only, 1000))
        assertEquals(Action.NONE, p.onScreen(Screen.SHORT_FORM, only, 1100))
    }

    @Test fun blocksOnColdStart() =
        assertEquals(Action.BACK, p.onScreen(Screen.SHORT_FORM, only, 0))

    @Test fun receivedReelAllowedUntilSwipe() {
        p.onScreen(Screen.DM_THREAD, only, 0)
        assertEquals(Action.NONE, p.onScreen(Screen.SHORT_FORM, only, 1000))
        p.onPagerScroll(0, 0, 2000, 1100)
        p.onScreen(Screen.UNKNOWN, only, 1500) // 댓글 창
        assertEquals(Action.NONE, p.onScreen(Screen.SHORT_FORM, only, 2000))
        p.onPagerScroll(1, 2000, 2000, 3000)
        assertEquals(Action.BACK, p.onScreen(Screen.SHORT_FORM, only, 3000))
    }

    @Test fun swipeDetectedWithoutIndex() {
        p.onScreen(Screen.DM_THREAD, only, 0)
        p.onScreen(Screen.SHORT_FORM, only, 1000)
        p.onPagerScroll(-1, 2000, 2000, 1100) // 열리는 중의 스크롤은 무시
        assertEquals(Action.NONE, p.onScreen(Screen.SHORT_FORM, only, 1200))
        p.onPagerScroll(-1, 700, 2000, 3000)
        p.onPagerScroll(-1, 700, 2000, 3100)
        assertEquals(Action.BACK, p.onScreen(Screen.SHORT_FORM, only, 3200))
    }

    @Test fun reopeningFromDmResetsSwipe() {
        receivedReelAllowedUntilSwipe()
        p.onScreen(Screen.DM_THREAD, only, 4000)
        assertEquals(Action.NONE, p.onScreen(Screen.SHORT_FORM, only, 5000))
    }

    @Test fun dmModes() {
        p.onScreen(Screen.DM_THREAD, DmMode.BLOCK_ALL, 0)
        assertEquals(Action.NONE, p.onScreen(Screen.SHORT_FORM, DmMode.ALLOW_ALL, 1000))
        p.onPagerScroll(0, 0, 2000, 1000)
        p.onPagerScroll(3, 0, 2000, 2000)
        assertEquals(Action.NONE, p.onScreen(Screen.SHORT_FORM, DmMode.ALLOW_ALL, 2000))
        assertEquals(Action.BACK, p.onScreen(Screen.SHORT_FORM, DmMode.BLOCK_ALL, 3000))
    }

    @Test fun goesHomeWhenBackFails() {
        val actions = (0..3).map { p.onScreen(Screen.SHORT_FORM, only, it * 1000L) }
        assertEquals(listOf(Action.BACK, Action.BACK, Action.BACK, Action.HOME), actions)
    }
}
