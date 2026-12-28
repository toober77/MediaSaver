package com.github.toober77.mediasaver

/**
 * github flavor：YouTube 社群貼文支援。
 * 連結辨識（youtube.com/post/…、youtu.be/post/…、community?lb=…）、貼文頁下載與圖片解析都只在 github 版。
 */
object YouTubeSupport {
    /** YouTube 頁面沿用原本的桌面瀏覽器 UA（避免拿到行動版或被擋）。 */
    private const val BROWSER_USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Safari/537.36"
    // 歐盟同意頁用的 cookie（SOCS 為「已接受」的標記）；一律先帶上，可避免被導到 consent.youtube.com
    private const val CONSENT_COOKIE = "SOCS=CAI; CONSENT=YES+1"

    /** 非 IG／Threads／FB 的主機（YouTube 頁面與圖床）用瀏覽器 UA，其餘用誠實的 App UA。 */
    fun userAgent(host: String, socialHost: Boolean): String = if (socialHost) HttpClient.APP_USER_AGENT else BROWSER_USER_AGENT

    fun cookie(socialHost: Boolean): String? = if (socialHost) null else CONSENT_COOKIE

    fun isConsentHtml(html: String): Boolean = html.contains("action=\"https://consent.youtube.com")

    /** 輸入是 YouTube 社群貼文時回傳連結，否則 null。 */
    fun parse(input: String?): Link? {
        val id = PostParser.postIdFromInput(input) ?: return null
        return Link.FlavorLink(PostParser.canonicalUrl(id), id, PostParser.extractUrl(input) ?: PostParser.canonicalUrl(id), id)
    }

    /** 下載 YouTube 貼文頁並解析圖片。 */
    fun fetchImages(link: Link.FlavorLink): List<PostImage> {
        val html = HttpClient.fetchHtml(link.canonicalUrl)
        return PostParser.parseImages(html, link.platformId)
    }
}
