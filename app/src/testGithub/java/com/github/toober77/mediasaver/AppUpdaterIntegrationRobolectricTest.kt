package com.github.toober77.mediasaver

import android.app.Dialog
import android.content.Intent
import android.content.pm.PackageManager
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toolbar
import com.github.toober77.appupdater.AboutUpdateView
import com.github.toober77.appupdater.UpdateIconView
import com.github.toober77.appupdater.UpdateSource
import com.github.toober77.appupdater.Updater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

/** github flavor：AppUpdater v1.1.1。唯一更新入口是設定頁最下方「應用程式更新」列；主畫面右上角只有設定齒輪。 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class AppUpdaterIntegrationRobolectricTest {
    private val app get() = RuntimeEnvironment.getApplication()
    private val prefs get() = app.getSharedPreferences("appupdater_github", 0)

    @Before fun setup() {
        prefs.edit().clear().commit()
        Updater.dialogPresenter = null
    }

    private fun idle() = shadowOf(android.os.Looper.getMainLooper()).idle()

    private fun waitFor(timeoutMs: Long = 5000, cond: () -> Boolean) {
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end && !cond()) { idle(); Thread.sleep(20) }
        idle()
    }

    private fun allViews(v: View, out: MutableList<View> = ArrayList()): List<View> {
        out.add(v)
        if (v is ViewGroup) for (i in 0 until v.childCount) allViews(v.getChildAt(i), out)
        return out
    }

    private fun launch(intent: Intent? = null): MainActivity =
        (if (intent == null) Robolectric.buildActivity(MainActivity::class.java)
        else Robolectric.buildActivity(MainActivity::class.java, intent)).setup().get()

    private fun share() = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "https://www.youtube.com/post/Ugkx")

    private fun toolbar(a: android.app.Activity) = allViews(a.window.decorView).filterIsInstance<Toolbar>().first()
    private fun settingsButton(a: android.app.Activity) = allViews(a.window.decorView).first { it.tag == "settings_button" }
    private fun texts(v: View) = allViews(v).filterIsInstance<TextView>().map { it.text.toString() }

    private fun cacheNewer() {
        prefs.edit().putString("latest_tag", "v99.0.0")
            .putString("latest_apk_url", "https://github.com/toober77/MediaSaver/releases/download/v99.0.0/MediaSaver-v99.0.0.apk")
            .putString("latest_apk_name", "MediaSaver-v99.0.0.apk")
            .putLong("last_check_ms", System.currentTimeMillis()).commit()
    }

    @Test fun usesGithubUpdaterPointingAtMediaSaverRepo() {
        val u = Updater.get(app)
        assertEquals(UpdateSource.GITHUB, u.source)
        val ai = app.packageManager.getApplicationInfo(app.packageName, PackageManager.GET_META_DATA)
        assertEquals("toober77/MediaSaver", ai.metaData?.getString("com.github.toober77.appupdater.GITHUB_REPO"))
    }

    @Test fun mainScreenHasSettingsGearAndNoUpdateEntry() {
        cacheNewer()
        val a = launch()
        assertEquals("MediaSaver", toolbar(a).title?.toString())
        val views = allViews(a.window.decorView)
        val gear = settingsButton(a)
        assertTrue("settings gear in title bar", allViews(toolbar(a)).contains(gear))
        assertEquals("設定", gear.contentDescription?.toString())
        assertTrue("no lib update icon on main screen", views.filterIsInstance<UpdateIconView>().isEmpty())
        assertTrue("no lib about row on main screen", views.filterIsInstance<AboutUpdateView>().isEmpty())
        assertNull(views.firstOrNull { it.tag == "update_button" })
        val t = texts(a.window.decorView)
        assertTrue("no 查看更新說明: $t", t.none { it.contains("查看更新說明") })
        assertTrue("no 檢查更新 entry: $t", t.none { it == "檢查更新" })
        assertTrue("no overflow menu items", toolbar(a).menu.size() == 0)
    }

    @Test fun normalLaunchRunsQuietCheckWithoutOpeningDialog() {
        launch()
        waitFor { prefs.getLong("last_check_ms", 0L) > 0L }
        assertTrue(prefs.getLong("last_check_ms", 0L) > 0L)
        assertNull("no dialog auto-opened", ShadowDialog.getLatestDialog()?.takeIf { it.isShowing })
    }

    @Test fun shareLaunchDoesNotCheckForUpdates() {
        launch(share())
        repeat(30) { idle(); Thread.sleep(20) }
        assertEquals("share launch must not run quiet check", 0L, prefs.getLong("last_check_ms", 0L))
    }

    private fun openSettings(a: MainActivity, fromShare: Boolean = false): SettingsActivity {
        settingsButton(a).performClick()
        idle()
        val next = shadowOf(a).nextStartedActivity
        assertNotNull("settings opened from gear", next)
        assertEquals(SettingsActivity::class.java.name, next.component!!.className)
        assertEquals(fromShare, next.getBooleanExtra(SettingsActivity.EXTRA_FROM_SHARE, false))
        return Robolectric.buildActivity(SettingsActivity::class.java, next).setup().get()
    }

    @Test fun settingsPageHasSingleAppUpdateRowAtBottom() {
        cacheNewer()
        val a = launch()
        val s = openSettings(a)
        val about = allViews(s.window.decorView).filterIsInstance<AboutUpdateView>().single()
        val t = texts(about)
        assertTrue("row title: $t", t.contains("應用程式更新"))
        assertTrue("subtitle shows update: $t", t.any { it.contains("有新版 v99.0.0") })
        assertTrue("no 查看更新說明 row: $t", t.none { it.contains("查看更新說明") })
        assertTrue("no GitHub page row: $t", t.none { it.contains("GitHub 頁面") })
        assertTrue("no 關於與更新 title: $t", t.none { it.contains("關於與更新") })
        val st = texts(s.window.decorView)
        assertTrue("settings page has no extra notes/github entries: $st", st.none { it.contains("查看更新說明") || it.contains("GitHub 頁面") })
        // 在設定頁最下方
        val root = s.window.decorView
        val loc = IntArray(2); about.getLocationInWindow(loc)
        assertTrue("about at bottom: " + loc[1] + " " + about.height + " " + root.height, loc[1] + about.height >= root.height - 8)
    }

    @Test fun tappingAppUpdateRowOpensDialogWithCurrentNotes() {
        prefs.edit().putLong("last_check_ms", System.currentTimeMillis()).commit()
        val s = openSettings(launch())
        val about = allViews(s.window.decorView).filterIsInstance<AboutUpdateView>().single()
        about.getChildAt(0).performClick()
        idle()
        val d: Dialog? = ShadowDialog.getLatestDialog()
        assertNotNull("dialog opened", d)
        assertTrue(d!!.isShowing)
        waitFor { texts(d.window!!.decorView).any { it.contains("支援 Android 16") } }
        val t = texts(d.window!!.decorView)
        assertTrue("lib dialog title: $t", t.contains(app.getString(com.github.toober77.appupdater.R.string.appupdater_title)))
        assertTrue("current notes in dialog: $t", t.any { it.contains("支援 Android 16") })
        assertTrue("GitHub link in dialog: $t", t.any { it == "GitHub" })
    }

    @Test fun settingsOpenedAfterShareDoesNotCheck() {
        val a = launch(share())
        repeat(10) { idle() }
        assertEquals(0L, prefs.getLong("last_check_ms", 0L))
        openSettings(a, fromShare = true)
        repeat(30) { idle(); Thread.sleep(20) }
        assertEquals("settings opened from a share session must not check", 0L, prefs.getLong("last_check_ms", 0L))
    }

    @Test fun manifestHasInstallPermissionFromLib() {
        val info = app.packageManager.getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS or PackageManager.GET_PROVIDERS)
        val perms = info.requestedPermissions?.toList() ?: emptyList()
        assertTrue(perms.contains("android.permission.REQUEST_INSTALL_PACKAGES"))
        val providers = info.providers?.map { it.authority } ?: emptyList()
        assertTrue("lib FileProvider: $providers", providers.contains("${app.packageName}.appupdater.fileprovider"))
        assertFalse("old FileProvider removed", providers.contains("${app.packageName}.update_provider"))
    }

    @Test fun oldUpdateClassesRemoved() {
        val loader = MainActivity::class.java.classLoader!!
        for (name in listOf("UpdateChecker", "UpdateUi", "UpdateSupport")) {
            val present = try { Class.forName("com.github.toober77.mediasaver.$name", false, loader); true } catch (_: ClassNotFoundException) { false }
            assertFalse("$name removed", present)
        }
    }
}
