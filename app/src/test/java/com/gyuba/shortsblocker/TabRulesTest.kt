package com.gyuba.shortsblocker

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TabRulesTest {
    @Test fun matchesOnlyTabLabels() {
        listOf("Shorts", " 릴스 ", "Reels, 5개 중 4번째 탭").forEach { assertTrue(it, TabRules.isLabel(it)) }
        listOf(null, "", "Shorts 만드는 법", "내 릴스").forEach { assertFalse("$it", TabRules.isLabel(it)) }
    }

    @Test fun acceptsBottomTabOnly() {
        assertTrue(TabRules.isTabArea(2190, 216, 150, 1080, 2400))
        assertFalse(TabRules.isTabArea(1200, 216, 150, 1080, 2400)) // 화면 중간
        assertFalse(TabRules.isTabArea(2190, 1080, 150, 1080, 2400)) // 탭 줄 전체
        assertFalse(TabRules.isTabArea(2190, 0, 0, 1080, 2400))
    }
}
