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

/** 兩個 flavor 共用：更新說明的自動顯示與手動入口。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class ReleaseNotesRobolectricTest {
    private val app get() = RuntimeEnvironment.getApplication()
    private val notesPrefs get() = app.getSharedPreferences("appupdater_release_notes", 0)
    private val controllers = mutableListOf<ActivityController<MainActivity>>()

    private val expected = listOf(
        "• 新增更新說明",
        "• 檢查更新改用共用元件，下載進度和安裝引導更穩定",
        "• GitHub 專案改名為 toober77/MediaSaver",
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

    @Test fun manualEntryOpensReleaseNotes() {
        notesPrefs.edit().putLong("seen_version_code", currentVersion()).commit()
        val a = launch(launcher()).get()
        assertTrue(showingDialogs().isEmpty())
        openManual(a)
        assertNotesShown()
    }

    @Test fun manualEntryWorksWhenOpenedFromShare() {
        val a = launch(share()).get()
        assertTrue(showingDialogs().isEmpty())
        openManual(a)
        assertNotesShown()
    }

    @Test fun manualEntryHiddenWhileShowingImagesAndReturnsWhenCleared() {
        notesPrefs.edit().putLong("seen_version_code", currentVersion()).commit()
        val a = launch(launcher()).get()
        val entry = entry(a)
        assertTrue(entry.isShown)
        a.showImagesForTest(listOf(PostImage("test", "example.invalid")), "test")
        assertEquals(View.GONE, entry.visibility)
        a.showImagesForTest(emptyList(), "test")
        assertEquals(View.VISIBLE, entry.visibility)
    }

    private fun entry(a: MainActivity): TextView =
        allViews(a.window.decorView).filterIsInstance<TextView>()
            .single { it.text.toString() == "查看更新說明" }

    private fun openManual(a: MainActivity) {
        val e = entry(a)
        assertTrue("entry visible", e.isShown)
        assertTrue(e.isClickable)
        e.performClick()
        idle()
    }
}
