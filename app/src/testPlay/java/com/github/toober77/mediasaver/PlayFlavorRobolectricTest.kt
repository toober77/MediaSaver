package com.github.toober77.mediasaver

import android.content.Intent
import android.content.pm.PackageManager
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toolbar
import com.github.toober77.appupdater.AboutUpdateView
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

/** play flavor：AppUpdater v1.1.1（updater-play）設定頁最下方「應用程式更新」列，不含 APK 下載與安裝權限，也不含 YouTube。 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class PlayFlavorRobolectricTest {
    private val app get() = RuntimeEnvironment.getApplication()
    private val prefs get() = app.getSharedPreferences("appupdater_play", 0)

    @Before fun setup() { prefs.edit().clear().commit() }

    private fun idle() = shadowOf(android.os.Looper.getMainLooper()).idle()

    private fun allViews(v: View, out: MutableList<View> = ArrayList(), visibleOnly: Boolean = false): List<View> {
        if (visibleOnly && v.visibility != View.VISIBLE) return out
        out.add(v)
        if (v is ViewGroup) for (i in 0 until v.childCount) allViews(v.getChildAt(i), out, visibleOnly)
        return out
    }

    private fun launch(intent: Intent? = null): MainActivity =
        (if (intent == null) Robolectric.buildActivity(MainActivity::class.java)
        else Robolectric.buildActivity(MainActivity::class.java, intent)).setup().get()

    private fun share() = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "hello")

    @Test fun usesPlayUpdater() {
        assertEquals(UpdateSource.PLAY, Updater.get(app).source)
    }

    @Test fun mainScreenHasTitleBarWithSettingsGearAndNoUpdateEntry() {
        val a = launch()
        val views = allViews(a.window.decorView)
        val bar = views.filterIsInstance<Toolbar>().first()
        assertEquals("MediaSaver", bar.title?.toString())
        val gear = views.firstOrNull { it.tag == "settings_button" }
        assertNotNull("settings gear on main screen", gear)
        assertTrue(allViews(bar).contains(gear!!))
        assertTrue("no lib update icon on main screen", views.filterIsInstance<com.github.toober77.appupdater.UpdateIconView>().isEmpty())
        assertNull("old gear removed", views.firstOrNull { it.tag == "update_button" })
        assertTrue("no 查看更新說明", views.filterIsInstance<TextView>().none { it.text.toString() == "查看更新說明" })
        assertTrue(views.any { it is android.widget.EditText })
    }

    @Test fun shareLaunchDoesNotCheckForUpdates() {
        val a = launch(share())
        repeat(30) { idle(); Thread.sleep(20) }
        assertEquals("share launch must not run quiet check", 0L, prefs.getLong("last_check_ms", 0L))
    }

    @Test fun settingsPageHasSingleAppUpdateRowWithoutGithubRow() {
        val s = Robolectric.buildActivity(SettingsActivity::class.java).setup().get()
        val about = allViews(s.window.decorView).filterIsInstance<AboutUpdateView>().single()
        val texts = allViews(about, visibleOnly = true).filterIsInstance<TextView>().map { it.text.toString() }
        assertTrue("row title: $texts", texts.contains("應用程式更新"))
        assertFalse("no GitHub page on play: $texts", texts.contains("GitHub 頁面"))
        assertFalse("no 查看更新說明: $texts", texts.any { it.contains("查看更新說明") })
        val root = s.window.decorView
        val loc = IntArray(2); about.getLocationInWindow(loc)
        assertTrue("about at bottom", loc[1] + about.height >= root.height - 8)
    }

    @Test fun settingsGearOpensSettingsFromShareWithoutCheck() {
        val a = launch(share())
        allViews(a.window.decorView).first { it.tag == "settings_button" }.performClick()
        idle()
        val next = shadowOf(a).nextStartedActivity
        assertNotNull(next)
        assertEquals(SettingsActivity::class.java.name, next.component!!.className)
        assertTrue(next.getBooleanExtra(SettingsActivity.EXTRA_FROM_SHARE, false))
        Robolectric.buildActivity(SettingsActivity::class.java, next).setup().get()
        repeat(30) { idle(); Thread.sleep(20) }
        assertEquals(0L, prefs.getLong("last_check_ms", 0L))
    }

    @Test fun settingsOpenedAfterShareDoesNotCheck() {
        val s = Robolectric.buildActivity(SettingsActivity::class.java,
            Intent(app, SettingsActivity::class.java).putExtra(SettingsActivity.EXTRA_FROM_SHARE, true)).setup().get()
        repeat(30) { idle(); Thread.sleep(20) }
        assertNotNull(s)
        assertEquals(0L, prefs.getLong("last_check_ms", 0L))
    }

    @Test fun noSelfUpdateClassesOrState() {
        val loader = MainActivity::class.java.classLoader!!
        for (name in listOf("UpdateChecker", "UpdateUi", "UpdateSupport")) {
            val present = try { Class.forName("com.github.toober77.mediasaver.$name", false, loader); true } catch (_: ClassNotFoundException) { false }
            assertFalse("$name must not be in play flavor", present)
        }
        for (name in listOf("com.github.toober77.appupdater.github.GithubUpdater", "com.github.toober77.appupdater.github.GithubUpdaterInitProvider")) {
            val present = try { Class.forName(name, false, loader); true } catch (_: ClassNotFoundException) { false }
            assertFalse("$name must not be in play flavor", present)
        }
        Thread.sleep(300)
        assertTrue("no update prefs written", app.getSharedPreferences("updates", 0).all.isEmpty())
        assertFalse("no updates cache dir", java.io.File(app.cacheDir, "updates").exists())
    }

    @Test fun manifestHasNoInstallPermissionOrFileProvider() {
        val pm = app.packageManager
        val info = pm.getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS or PackageManager.GET_PROVIDERS)
        val perms = info.requestedPermissions?.toList() ?: emptyList()
        assertFalse("REQUEST_INSTALL_PACKAGES absent", perms.contains("android.permission.REQUEST_INSTALL_PACKAGES"))
        assertTrue("INTERNET kept", perms.contains("android.permission.INTERNET"))
        val providers = info.providers?.map { it.name } ?: emptyList()
        assertFalse("no FileProvider", providers.contains("androidx.core.content.FileProvider"))
        assertFalse("no AppUpdater FileProvider", providers.any { it.contains("FileProvider") })
        val authorities = info.providers?.map { it.authority } ?: emptyList()
        assertFalse("no apk-install provider", authorities.any { it.endsWith("fileprovider") || it.endsWith("update_provider") })
        assertEquals("com.github.toober77.mediasaver", app.packageName)
    }

    @Test fun noStartedActivitiesOnResume() {
        val c = Robolectric.buildActivity(MainActivity::class.java).setup()
        c.pause().resume()
        assertNull(shadowOf(c.get()).nextStartedActivity)
    }

    // ---------- 上架準備：通用包名／名稱，且不含 YouTube ----------

    private fun texts(a: android.app.Activity): List<String> =
        allViews(a.window.decorView, visibleOnly = true).filterIsInstance<TextView>().flatMap {
            listOfNotNull(it.text?.toString(), it.hint?.toString(), it.contentDescription?.toString())
        } + allViews(a.window.decorView).filterIsInstance<Toolbar>().flatMap { listOfNotNull(it.title?.toString(), it.subtitle?.toString()) }

    private fun assertNoYouTube(t: List<String>) {
        for (s in t) {
            assertFalse("YouTube text on screen: $s", s.contains("YouTube", ignoreCase = true))
            assertFalse("YT text on screen: $s", Regex("(?i)(^|[^a-z])yt([^a-z]|$)").containsMatchIn(s))
            assertFalse("old name on screen: $s", s.contains("YTPostImage", ignoreCase = true))
            assertFalse("GitHub text on screen: $s", s.contains("GitHub", ignoreCase = true))
        }
    }

    @Test fun packageAndAppNameAreGeneric() {
        assertEquals("com.github.toober77.mediasaver", app.packageName)
        assertEquals("com.github.toober77.mediasaver", MainActivity::class.java.name.substringBeforeLast('.'))
        assertEquals("MediaSaver", app.getString(R.string.app_name))
        assertEquals("MediaSaver", app.applicationInfo.loadLabel(app.packageManager).toString())
    }

    @Test fun mainScreenHintsHaveNoYouTubeText() {
        val a = launch()
        val t = texts(a)
        assertTrue("has 抓 button", t.contains("抓"))
        assertTrue("generic input hint", t.contains("貼上 IG、Threads 或 FB 貼文連結"))
        assertNoYouTube(t)
    }

    @Test fun settingsScreenHasNoYouTubeText() {
        val s = Robolectric.buildActivity(SettingsActivity::class.java).setup().get()
        assertNoYouTube(texts(s))
    }

    @Test fun allStringResourcesHaveNoYouTubeOrOldName() {
        val r = R.string::class.java
        for (f in r.fields) {
            val v = app.getString(f.getInt(null))
            assertFalse("${f.name} mentions YouTube: $v", v.contains("youtube", ignoreCase = true))
            assertFalse("${f.name} mentions old name: $v", v.contains("ytpostimage", ignoreCase = true))
        }
    }

    @Test fun youTubeLinksAreNotHandled() {
        for (u in listOf(
            "https://www.youtube.com/post/UgkxruCFoMbuqHeiXLzDnT2c3GPDomU4aju5",
            "https://youtu.be/post/UgkxruCFoMbuqHeiXLzDnT2c3GPDomU4aju5",
            "https://www.youtube.com/channel/UCZBxdXr_5HXL66NJfB6mKzA/community?lb=UgkxruCFoMbuqHeiXLzDnT2c3GPDomU4aju5",
            "UgkxruCFoMbuqHeiXLzDnT2c3GPDomU4aju5",
        )) {
            assertNull("play must not handle $u", LinkParser.parse(u))
            assertNull("play must not extract $u", LinkParser.extractUrl(u))
            assertNull(YouTubeSupport.parse(u))
        }
        assertTrue(LinkParser.parse("https://www.instagram.com/p/DA4eKVWJTTT/") is Link.Instagram)
        assertTrue(LinkParser.parse("https://www.threads.net/@natgeo/post/Dgi2_IrmEQ4") is Link.Threads)
    }

    @Test fun noYouTubeClassesInPlayFlavor() {
        val loader = MainActivity::class.java.classLoader!!
        for (name in listOf("YouTubeClient", "PostParser")) {
            val present = try { Class.forName("com.github.toober77.mediasaver.$name", false, loader); true } catch (_: ClassNotFoundException) { false }
            assertFalse("$name must not be in play flavor", present)
        }
        assertFalse(Link::class.java.declaredClasses.any { it.simpleName.contains("YouTube") })
    }

    @Test fun youTubeLinkShowsInvalidLinkMessage() {
        val a = launch()
        val input = allViews(a.window.decorView).filterIsInstance<android.widget.EditText>().first()
        input.setText("https://www.youtube.com/post/UgkxruCFoMbuqHeiXLzDnT2c3GPDomU4aju5")
        input.onEditorAction(android.view.inputmethod.EditorInfo.IME_ACTION_GO)
        idle()
        val status = texts(a)
        assertTrue("invalid link message shown: $status", status.any { it.startsWith("這不是有效的貼文連結") })
        val others = allViews(a.window.decorView).filterIsInstance<TextView>().filter { it !== input }
            .flatMap { listOfNotNull(it.text?.toString(), it.hint?.toString()) }
        assertTrue("no YouTube wording outside input: $others", others.none { it.contains("YouTube", ignoreCase = true) })
    }
}
