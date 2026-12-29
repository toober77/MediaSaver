package com.github.toober77.mediasaver

import android.content.Intent
import android.content.pm.PackageManager
import android.view.View
import android.view.ViewGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** play flavor：主畫面沒有更新按鈕／紅點，也沒有自我更新程式與安裝權限。 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class PlayFlavorRobolectricTest {
    private fun allViews(v: View, out: MutableList<View> = ArrayList()): List<View> {
        out.add(v)
        if (v is ViewGroup) for (i in 0 until v.childCount) allViews(v.getChildAt(i), out)
        return out
    }

    private fun launch(intent: Intent? = null): MainActivity =
        (if (intent == null) Robolectric.buildActivity(MainActivity::class.java)
        else Robolectric.buildActivity(MainActivity::class.java, intent)).setup().get()

    private fun assertNoUpdateUi(a: MainActivity) {
        val views = allViews(a.window.decorView)
        assertNull("no update button", views.firstOrNull { it.tag == "update_button" })
        assertNull("no update red dot", views.firstOrNull { it.tag == "update_dot" })
        assertTrue("no view described as 檢查更新", views.none { it.contentDescription?.toString() == "檢查更新" })
    }

    @Test fun mainScreenHasNoUpdateButtonOrDot() {
        val a = launch()
        assertNoUpdateUi(a)
        // 主畫面其他功能仍在
        assertTrue(allViews(a.window.decorView).any { it is android.widget.EditText })
    }

    @Test fun shareLaunchHasNoUpdateUi() {
        val a = launch(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "hello"))
        assertNoUpdateUi(a)
    }

    @Test fun noSelfUpdateClassesOrState() {
        val loader = MainActivity::class.java.classLoader!!
        for (name in listOf("UpdateChecker", "UpdateUi", "UpdateSupport")) {
            val present = try { Class.forName("com.github.toober77.mediasaver.$name", false, loader); true } catch (_: ClassNotFoundException) { false }
            assertFalse("$name must not be in play flavor", present)
        }
        val app = RuntimeEnvironment.getApplication()
        // 沒有任何更新相關的偏好設定被寫入（例如 last_check）
        Thread.sleep(300)
        val prefs = app.getSharedPreferences("updates", 0)
        assertTrue("no update prefs written", prefs.all.isEmpty())
        assertFalse("no updates cache dir", java.io.File(app.cacheDir, "updates").exists())
    }

    @Test fun manifestHasNoInstallPermissionOrFileProvider() {
        val app = RuntimeEnvironment.getApplication()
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
        assertFalse("show_update_button is false", app.resources.getBoolean(R.bool.show_update_button))
        assertEquals("com.github.toober77.mediasaver", app.packageName)
    }

    @Test fun noStartedActivitiesOnResume() {
        val c = Robolectric.buildActivity(MainActivity::class.java).setup()
        c.pause().resume()
        assertNull(shadowOf(c.get()).nextStartedActivity)
    }

    // ---------- 上架準備：通用包名／名稱，且不含 YouTube ----------

    private fun texts(a: MainActivity): List<String> =
        allViews(a.window.decorView).filterIsInstance<android.widget.TextView>().flatMap {
            listOfNotNull(it.text?.toString(), it.hint?.toString(), it.contentDescription?.toString())
        }

    @Test fun packageAndAppNameAreGeneric() {
        val app = RuntimeEnvironment.getApplication()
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
        for (s in t) {
            assertFalse("YouTube text on screen: $s", s.contains("YouTube", ignoreCase = true))
            assertFalse("YT text on screen: $s", Regex("(?i)(^|[^a-z])yt([^a-z]|$)").containsMatchIn(s))
            assertFalse("old name on screen: $s", s.contains("YTPostImage", ignoreCase = true))
        }
    }

    @Test fun allStringResourcesHaveNoYouTubeOrOldName() {
        val app = RuntimeEnvironment.getApplication()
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
        // IG／Threads／FB 仍可辨識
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
        val go = allViews(a.window.decorView).filterIsInstance<android.widget.Button>().first { it.text.toString() == "抓" }
        input.onEditorAction(android.view.inputmethod.EditorInfo.IME_ACTION_GO)
        shadowOf(android.os.Looper.getMainLooper()).idle()
        val status = texts(a)
        assertTrue("invalid link message shown: $status", status.any { it.startsWith("這不是有效的貼文連結") })
        // 輸入框本身顯示使用者貼上的網址，其餘文字不可出現 YouTube
        val others = allViews(a.window.decorView).filterIsInstance<android.widget.TextView>().filter { it !== input }
            .flatMap { listOfNotNull(it.text?.toString(), it.hint?.toString()) }
        assertTrue("no YouTube wording outside input: $others", others.none { it.contains("YouTube", ignoreCase = true) })
    }


}
