package com.gyuba.shortsblocker

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import android.provider.Settings as SystemSettings

class MainActivity : Activity() {
    private lateinit var settings: Settings
    private lateinit var status: TextView
    private lateinit var log: TextView
    private lateinit var debugPanel: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = Settings(this)
        val pad = dp(20)
        val content = column().apply { setPadding(pad, pad, pad, pad) }

        status = text("", 18f)
        content.addView(status)
        content.addView(button("접근성 설정 열기") {
            startActivity(Intent(SystemSettings.ACTION_ACCESSIBILITY_SETTINGS))
        })

        content.addView(title("차단할 앱"))
        content.addView(switch("인스타그램 릴스", settings.instagram) { settings.instagram = it })
        content.addView(switch("유튜브 쇼츠", settings.youtube) { settings.youtube = it })

        content.addView(title("하단 탭 가리기 (터치도 막음)"))
        content.addView(switch("인스타그램 릴스 탭", settings.hideInstagramTab) { settings.hideInstagramTab = it })
        content.addView(switch("유튜브 Shorts 탭", settings.hideYoutubeTab) { settings.hideYoutubeTab = it })

        content.addView(title("가림막 색"))
        content.addView(choices(
            listOf("자동 (폰 설정 따라감)", "밝게", "어둡게"),
            settings.coverColor.ordinal,
        ) { settings.coverColor = CoverColor.entries[it] })

        content.addView(title("DM으로 받은 릴스"))
        content.addView(choices(
            listOf("모두 막기", "받은 것만 보기 (넘기면 차단)", "제한 없이 보기"),
            settings.dmMode.ordinal,
        ) { settings.dmMode = DmMode.entries[it] })

        content.addView(title("문제 해결"))
        debugPanel = column()
        content.addView(switch("디버그 모드", settings.debug) {
            settings.debug = it
            if (!it) DebugLog.clear()
            refresh()
        })
        log = text("", 12f).apply { setTextIsSelectable(true) }
        debugPanel.addView(text("켜 둔 채로 문제가 생긴 화면을 연 뒤 돌아와서 복사하세요. 화면 요소의 ID만 기록하고 글자 내용은 기록하지 않습니다.", 14f))
        debugPanel.addView(button("기록 복사") {
            getSystemService(ClipboardManager::class.java)
                .setPrimaryClip(ClipData.newPlainText("shorts-blocker", DebugLog.dump()))
            Toast.makeText(this, "복사했어요", Toast.LENGTH_SHORT).show()
        })
        debugPanel.addView(button("기록 지우기") { DebugLog.clear(); refresh() })
        debugPanel.addView(log)
        content.addView(debugPanel)

        setContentView(ScrollView(this).apply {
            fitsSystemWindows = true
            addView(content)
        })
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        status.text = if (serviceEnabled()) "차단이 켜져 있어요" else "차단이 꺼져 있어요. 접근성 설정에서 '${getString(R.string.app_name)}'를 켜 주세요."
        debugPanel.visibility = if (settings.debug) View.VISIBLE else View.GONE
        log.text = DebugLog.dump().ifEmpty { "아직 기록이 없어요" }
    }

    private fun serviceEnabled(): Boolean {
        val me = ComponentName(this, BlockerService::class.java)
        return SystemSettings.Secure
            .getString(contentResolver, SystemSettings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            .orEmpty()
            .split(':')
            .any { ComponentName.unflattenFromString(it) == me }
    }

    private fun choices(labels: List<String>, selected: Int, onChange: (Int) -> Unit) = RadioGroup(this).apply {
        labels.forEachIndexed { index, label ->
            addView(RadioButton(context).apply {
                id = index + 1
                text = label
                minHeight = dp(48)
            })
        }
        check(selected + 1)
        setOnCheckedChangeListener { _, id -> onChange(id - 1) }
    }

    private fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

    private fun text(value: String, size: Float) = TextView(this).apply {
        text = value
        textSize = size
    }

    private fun title(value: String) = text(value, 16f).apply { setPadding(0, dp(24), 0, dp(4)) }

    private fun button(label: String, onClick: () -> Unit) = Button(this).apply {
        text = label
        setOnClickListener { onClick() }
    }

    private fun switch(label: String, value: Boolean, onChange: (Boolean) -> Unit) = Switch(this).apply {
        text = label
        minHeight = dp(48)
        isChecked = value
        setOnCheckedChangeListener { _, checked -> onChange(checked) }
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
