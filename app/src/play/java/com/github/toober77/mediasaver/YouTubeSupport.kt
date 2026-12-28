package com.github.toober77.mediasaver

/**
 * play flavor：不含 YouTube 支援。
 * 不辨識 YouTube 連結、不下載 YouTube 貼文頁，所有請求一律使用誠實的 App UA。
 */
object YouTubeSupport {
    @Suppress("UNUSED_PARAMETER")
    fun userAgent(host: String, socialHost: Boolean): String = HttpClient.APP_USER_AGENT

    @Suppress("UNUSED_PARAMETER")
    fun cookie(socialHost: Boolean): String? = null

    @Suppress("UNUSED_PARAMETER")
    fun isConsentHtml(html: String): Boolean = false

    @Suppress("UNUSED_PARAMETER")
    fun parse(input: String?): Link? = null

    @Suppress("UNUSED_PARAMETER")
    fun fetchImages(link: Link.FlavorLink): List<PostImage> = emptyList()
}
