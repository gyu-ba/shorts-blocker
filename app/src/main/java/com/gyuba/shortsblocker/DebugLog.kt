package com.gyuba.shortsblocker

/** 화면 요소의 ID 만 메모리에 잠깐 보관한다. 글자 내용은 담지 않고 파일로도 저장하지 않는다. */
object DebugLog {
    private const val MAX = 12
    private val entries = ArrayDeque<String>()
    private var lastKey = ""

    fun screen(pkg: String, screen: Screen, ids: Set<String>) {
        val key = "$pkg $screen ${ids.sorted()}"
        if (key == lastKey) return
        lastKey = key
        add("[${pkg.substringAfterLast('.')}] $screen\n${ids.sorted().joinToString(", ")}")
    }

    fun add(line: String) {
        entries.addLast(line)
        while (entries.size > MAX) entries.removeFirst()
    }

    fun clear() {
        entries.clear()
        lastKey = ""
    }

    fun dump() = entries.joinToString("\n\n")
}
