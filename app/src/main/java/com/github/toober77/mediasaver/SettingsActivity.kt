package com.github.toober77.mediasaver

import android.app.Activity
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toolbar
import com.github.toober77.appupdater.AboutUpdateView

/**
 * 設定頁：最下方放 lib AppUpdater v1.1.1 的「應用程式更新」列（AboutUpdateView），這是 App 唯一的更新入口。
 * 從主畫面標題列右上角的設定齒輪進入。
 */
class SettingsActivity : Activity() {
    private lateinit var aboutView: AboutUpdateView

    private fun dp(v: Int) = (v * resources.displayMetrics.density + 0.5f).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SystemBarInsets.enableEdgeToEdge(this)
        // 從分享選單進入主畫面後再開設定頁：不自動安靜檢查（維持「分享進入不檢查更新」）
        val fromShare = intent?.getBooleanExtra(EXTRA_FROM_SHARE, false) == true

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(COL_BG)
        }
        SystemBarInsets.pad(root, includeIme = false)
        val bar = Toolbar(this).apply {
            title = getString(R.string.settings)
            setTitleTextColor(COL_TEXT)
            setBackgroundColor(COL_BG)
            navigationIcon = getDrawable(R.drawable.ic_arrow_back)?.apply { setTint(COL_TEXT) }
            setNavigationContentDescription(R.string.back)
            setNavigationOnClickListener { finish() }
            tag = "settings_title_bar"
        }
        root.addView(bar, LinearLayout.LayoutParams(-1, dp(52)))

        aboutView = AboutUpdateView(this).apply {
            // 登記本版更新內容，讓更新視窗顯示「本版更新內容」
            setReleaseNotesRes(R.string.release_notes)
            if (fromShare) setAutoCheck(false)
            tag = "about_update"
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            // 「應用程式更新」固定放在設定頁最下方
            addView(View(this@SettingsActivity), LinearLayout.LayoutParams(-1, 0, 1f))
            addView(aboutView, LinearLayout.LayoutParams(-1, -2))
        }
        root.addView(ScrollView(this).apply {
            isFillViewport = true
            addView(content, android.widget.FrameLayout.LayoutParams(-1, -1))
        }, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        aboutView.refresh()
    }

    companion object {
        const val EXTRA_FROM_SHARE = "from_share"
        private const val COL_BG = 0xFF121212.toInt()
        private const val COL_TEXT = 0xFFE6E6E6.toInt()
    }
}
