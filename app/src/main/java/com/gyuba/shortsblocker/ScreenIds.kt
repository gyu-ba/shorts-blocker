package com.gyuba.shortsblocker

/** 인스타그램이나 유튜브 업데이트로 감지가 깨지면 여기만 고치면 된다. */
object ScreenIds {
    const val INSTAGRAM = "com.instagram.android"
    const val YOUTUBE = "com.google.android.youtube"

    val shortForm = mapOf(
        INSTAGRAM to listOf("clips_viewer_view_pager"),
        YOUTUBE to listOf("reel_recycler", "reel_watch_fragment_root", "reel_player_page_container"),
    )
    val dmThread = mapOf(
        INSTAGRAM to listOf("row_thread_composer_edittext", "direct_thread_header", "thread_title"),
    )
    /** 가릴 하단 탭. ID 로 못 찾으면 이름으로 찾는다. */
    val tab = mapOf(INSTAGRAM to listOf("clips_tab"))
    val tabNames = mapOf(
        INSTAGRAM to listOf("Reels", "릴스"),
        YOUTUBE to listOf("Shorts", "쇼츠"),
    )

    /** 하단 탭이 보이면 피드, 탐색, 프로필 같은 일반 화면이다. */
    val other = mapOf(
        INSTAGRAM to listOf("tab_bar"),
        YOUTUBE to listOf("pivot_bar", "watch_player"),
    )
}
