package com.github.toober77.mediasaver

import android.app.Application

/** App 行程啟動（每個行程只會執行一次，早於任何 Activity／Service）。 */
class App : Application() {
    override fun onCreate() {
        super.onCreate()
        // 在背景清掉上次行程留在 cacheDir/video_trim 的影片暫存檔（不影響這次行程使用中的檔案）
        VideoCache.startStartupCleanup(this)
        ensureUpdaterRegistered()
    }

    /**
     * AppUpdater 由 lib manifest 內的初始化 ContentProvider 註冊 Updater 實作。
     * 實機上系統會在 Application.onCreate 之前建立它；Robolectric 單元測試不會自動建立 library 的 provider，
     * 所以這裡主動取得一次該 provider（已建立時只是取得既有實例，不會重複初始化）。
     */
    private fun ensureUpdaterRegistered() {
        for (suffix in listOf("appupdater.github-init", "appupdater.play-init")) {
            try {
                contentResolver.acquireContentProviderClient("$packageName.$suffix")?.close()
            } catch (_: Throwable) {
            }
        }
    }
}
