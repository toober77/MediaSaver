package com.github.toober77.mediasaver

import android.app.AlertDialog
import android.content.Intent
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.github.toober77.appupdater.ReleaseNotes
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog

/** 兩個 flavor 共用：更新說明的自動顯示；手動入口改由 lib 更新視窗顯示本版更新內容。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class ReleaseNotesRobolectricTest {
    private val app get() = RuntimeEnvironment.getApplication()
    private val notesPrefs get() = app.getSharedPreferences("appupdater_release_notes", 0)
    private val controllers = mutableListOf<ActivityController<MainActivity>>()

    private val expected = listOf(
        "• 新增設定頁，更新入口移到設定頁最下方「應用程式更新」",
        "• 更新元件升級到 v1.1.1，更新視窗直接顯示本版說明與 GitHub 頁面",
        "• 移除主畫面右上角更新圖示與「查看更新說明」按鈕",
    ).joinToString("\n")

    @Before fun setup() {
        ReleaseNotes.presenter = null
        // 不連網：把上次檢查時間設為現在
        app.getSharedPreferences("appupdater_github", 0).edit().clear()
            .putLong("last_check_ms", System.currentTimeMillis()).commit()
        notesPrefs.edit().clear().putLong("seen_version_code", currentVersion() - 1).commit()
    }

    @After fun cleanup() {
        for (c in controllers) {
            try { c.pause().stop().destroy() } catch (_: Throwable) {}
        }
        ReleaseNotes.presenter = null
    }

    @Suppress("DEPRECATION")
    private fun currentVersion(): Long =
        app.packageManager.getPackageInfo(app.packageName, 0).longVersionCode

    private fun idle() = shadowOf(android.os.Looper.getMainLooper()).idle()

    private fun allViews(v: View, out: MutableList<View> = ArrayList()): List<View> {
        out.add(v)
        if (v is ViewGroup) for (i in 0 until v.childCount) allViews(v.getChildAt(i), out)
        return out
    }

    private fun launcher() = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)

    private fun share() = Intent(Intent.ACTION_SEND).setType("text/plain")
        .putExtra(Intent.EXTRA_TEXT, "not a link")

    private fun launch(i: Intent): ActivityController<MainActivity> {
        val c = Robolectric.buildActivity(MainActivity::class.java, i).setup()
        controllers.add(c)
        idle()
        return c
    }

    private fun showingDialogs(): List<android.app.Dialog> =
        ShadowDialog.getShownDialogs().filter { it.isShowing }

    private fun dialogTexts(d: android.app.Dialog): List<String> =
        allViews(d.window!!.decorView).filterIsInstance<TextView>().map { it.text.toString() }

    private fun assertNotesShown(): AlertDialog {
        val ds = showingDialogs()
        assertEquals("one dialog shown", 1, ds.size)
        val d = ds.single() as AlertDialog
        val texts = dialogTexts(d)
        assertTrue("release notes content: $texts", texts.contains(expected))
        assertTrue("release notes title: $texts", texts.any { it.startsWith("更新說明") })
        return d
    }

    @Test fun launcherShowsReleaseNotesOnceAfterUpdate() {
        assertEquals(expected, app.getString(R.string.release_notes))
        val c = launch(launcher())
        assertNotesShown().dismiss()
        assertEquals(currentVersion(), notesPrefs.getLong("seen_version_code", -1))
        c.recreate()
        idle()
        assertTrue("not shown again after recreation", showingDialogs().isEmpty())
        launch(launcher())
        assertTrue("not shown again on next launch", showingDialogs().isEmpty())
    }

    @Test fun recreationDoesNotTriggerNotes() {
        notesPrefs.edit().putLong("seen_version_code", currentVersion()).commit()
        val c = launch(launcher())
        notesPrefs.edit().putLong("seen_version_code", currentVersion() - 1).commit()
        c.recreate()
        idle()
        assertTrue(showingDialogs().isEmpty())
    }

    @Test fun shareLaunchDoesNotShowAndLaterLauncherLaunchDoes() {
        launch(share())
        assertTrue("share must not show release notes", showingDialogs().isEmpty())
        launch(Intent(Intent.ACTION_SEND).setType("image/png"))
        assertTrue("other share must not show release notes", showingDialogs().isEmpty())
        launch(Intent(Intent.ACTION_SEND_MULTIPLE).setType("text/plain"))
        assertTrue("multiple share must not show release notes", showingDialogs().isEmpty())
        assertEquals("share must not consume the notes", currentVersion() - 1,
            notesPrefs.getLong("seen_version_code", -1))
        launch(launcher())
        assertNotesShown()
    }

    @Test fun shareIntoExistingActivityDoesNotShow() {
        notesPrefs.edit().putLong("seen_version_code", currentVersion()).commit()
        val c = launch(launcher())
        notesPrefs.edit().putLong("seen_version_code", currentVersion() - 1).commit()
        c.newIntent(share())
        idle()
        assertTrue(showingDialogs().isEmpty())
    }

    @Test fun mainScreenNoLongerHasManualReleaseNotesEntry() {
        notesPrefs.edit().putLong("seen_version_code", currentVersion()).commit()
        val a = launch(launcher()).get()
        val texts = allViews(a.window.decorView).filterIsInstance<TextView>().map { it.text.toString() }
        assertTrue("manual entry removed: $texts", texts.none { it == "查看更新說明" })
    }

    @Test fun updateDialogShowsCurrentReleaseNotes() {
        notesPrefs.edit().putLong("seen_version_code", currentVersion()).commit()
        val a = launch(launcher()).get()
        com.github.toober77.appupdater.Updater.get(a).showDialog(a)
        idle()
        val d = showingDialogs().single()
        val end = System.currentTimeMillis() + 5000
        while (System.currentTimeMillis() < end && dialogTexts(d).none { it.contains("新增設定頁") }) { idle(); Thread.sleep(20) }
        val texts = dialogTexts(d)
        assertTrue("current notes shown in update dialog: $texts", texts.any { it.contains(expected) })
    }
}
