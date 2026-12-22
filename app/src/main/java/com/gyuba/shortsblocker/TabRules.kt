package com.gyuba.shortsblocker

enum class CoverColor { AUTO, LIGHT, DARK }

/** 찾은 요소가 정말 하단 탭인지 확인한다. 본문의 "Shorts" 글자를 덮지 않기 위한 규칙. */
object TabRules {
    private val labels = listOf("shorts", "쇼츠", "reels", "릴스")

    fun isLabel(value: CharSequence?): Boolean {
        val text = value?.toString()?.trim()?.lowercase() ?: return false
        return labels.any { text == it || text.startsWith("$it,") }
    }

    fun isTabArea(top: Int, width: Int, height: Int, screenWidth: Int, screenHeight: Int) =
        width > 0 && height > 0 &&
            width <= screenWidth / 3 &&
            height <= screenHeight / 8 &&
            top >= screenHeight * 4 / 5
}
