package com.github.toober77.mediasaver

/** 輸入的連結屬於哪個平台。 */
sealed class Link {
    abstract val canonicalUrl: String
    /** 存檔檔名前綴：flavor 專屬平台（github 版 YouTube）＝貼文 ID；IG＝`ig_<shortcode>`。 */
    abstract val filePrefix: String

    /**
     * 由 flavor 提供的額外平台連結（github 版：YouTube 社群貼文，由 [YouTubeSupport] 產生；play 版不會產生）。
     * [extractedUrl] 是分享文字中原本的網址（用來填入輸入框）。
     */
    data class FlavorLink(
        override val canonicalUrl: String,
        override val filePrefix: String,
        val extractedUrl: String,
        val platformId: String,
    ) : Link()

    data class Instagram(val link: IgLink) : Link() {
        override val canonicalUrl get() = link.canonicalUrl
        override val filePrefix get() = "ig_${link.code}"
    }
    /** Facebook（v1.6.0 起，實驗性）。分享短連結／fb.watch 尚未解析時 [filePrefix] 暫時為空字串。 */
    data class Facebook(val link: FacebookLink) : Link() {
        override val canonicalUrl get() = link.url
        override val filePrefix get() = link.id?.let { "fb_$it" } ?: ""
    }
    /** Threads（v1.5.0 起，實驗性）。短連結 `/share/<token>` 尚未解析時 [ThreadsLink.code] 為 null，[filePrefix] 暫時為空字串。 */
    data class Threads(val link: ThreadsLink) : Link() {
        override val canonicalUrl get() = link.canonicalUrl
        override val filePrefix get() = link.code?.let { "th_$it" } ?: ""
    }
}

/** 自動判斷貼文平台：先問 flavor 專屬平台（github 版的 YouTube），再判斷 Threads、Instagram、Facebook。 */
object LinkParser {
    fun parse(input: String?): Link? {
        if (input.isNullOrBlank()) return null
        YouTubeSupport.parse(input)?.let { return it }
        ThreadsParser.parseLink(input)?.let { return Link.Threads(it) }
        InstagramParser.parseLink(input)?.let { return Link.Instagram(it) }
        FacebookParser.parseLink(input)?.let { return Link.Facebook(it) }
        return null
    }

    /** 分享文字中的第一個可辨識連結（用來填入輸入框）；找不到回傳 null。 */
    fun extractUrl(text: String?): String? {
        val link = parse(text) ?: return null
        return when (link) {
            is Link.FlavorLink -> link.extractedUrl
            is Link.Instagram -> link.canonicalUrl
            is Link.Threads -> link.canonicalUrl
            is Link.Facebook -> link.canonicalUrl
        }
    }
}
