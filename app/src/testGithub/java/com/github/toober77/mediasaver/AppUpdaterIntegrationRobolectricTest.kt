package com.github.toober77.mediasaver

import android.app.Dialog
import android.content.Intent
import android.content.pm.PackageManager
import android.view.View
import android.view.ViewGroup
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

/** github flavor：右上角齒輪改接共用 lib AppUpdater（v1.0.2）。 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class AppUpdaterIntegrationRobolectricTest {
    private val app get() = RuntimeEnvironment.getApplication()
    /** AppUpdater GitHub 版的快取（不連網）。 */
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

    private fun gear(a: MainActivity) = allViews(a.window.decorView).firstOrNull { it.tag == "update_button" }

    /** 快取一個比目前版本新的 release，並把上次檢查時間設為現在（安靜檢查不會連網）。 */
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

    @Test fun mainScreenShowsGearWithoutDotWhenNoUpdate() {
        prefs.edit().putLong("last_check_ms", System.currentTimeMillis()).commit()
        val a = launch()
        val g = gear(a)
        assertNotNull("gear shown", g)
        assertEquals("檢查更新", g!!.contentDescription?.toString())
        assertFalse("no dot without update", a.updateDotVisibleForTest())
    }

    @Test fun normalLaunchRestoresDotFromCache() {
        cacheNewer()
        val a = launch()
        waitFor { a.updateDotVisibleForTest() }
        assertTrue("red dot shown from cached newer release", a.updateDotVisibleForTest())
        assertNull("no dialog auto-opened", ShadowDialog.getLatestDialog()?.takeIf { it.isShowing })
    }

    @Test fun tappingGearOpensAppUpdaterDialog() {
        cacheNewer()
        val a = launch()
        gear(a)!!.performClick()
        idle()
        val d: Dialog? = ShadowDialog.getLatestDialog()
        assertNotNull("dialog opened", d)
        assertTrue(d!!.isShowing)
        val texts = allViews(d.window!!.decorView).filterIsInstance<android.widget.TextView>().map { it.text.toString() }
        assertTrue("lib dialog title: $texts", texts.contains(app.getString(com.github.toober77.appupdater.R.string.appupdater_title)))
    }

    @Test fun shareLaunchDoesNotCheckForUpdates() {
        // 從未檢查過：一般開啟會連網並記錄時間；分享進入則不應記錄
        val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "https://www.youtube.com/post/Ugkx")
        launch(i)
        repeat(30) { idle(); Thread.sleep(20) }
        assertEquals("share launch must not run quiet check", 0L, prefs.getLong("last_check_ms", 0L))
    }

    @Test fun shareLaunchStillShowsGearAndCachedDot() {
        cacheNewer()
        val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "https://www.youtube.com/post/Ugkx")
        val a = launch(i)
        assertNotNull(gear(a))
        assertTrue("cached dot restored without network", a.updateDotVisibleForTest())
    }

    @Test fun normalLaunchRunsQuietCheck() {
        // 對照組：一般開啟會進行安靜檢查並記錄嘗試時間（不論連網成功與否）
        launch()
        waitFor { prefs.getLong("last_check_ms", 0L) > 0L }
        assertTrue(prefs.getLong("last_check_ms", 0L) > 0L)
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
