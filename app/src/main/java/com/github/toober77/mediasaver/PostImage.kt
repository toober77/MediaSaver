package com.github.toober77.mediasaver

/**
 * 貼文中的一張圖片。以圖床 ID 組網址的平台：[id] 是圖片 ID（網址 `=` 之前那一段），[host] 是圖床主機名稱，網址由 id 組出；
 * Instagram：[fullUrl] 直接給原尺寸網址（簽章網址，會過期），[thumb] 為較小的縮圖變體（可為 null）。
 */
enum class MediaKind { IMAGE, VIDEO }

/**
 * 貼文中的一個項目（圖片或 IG 影片）。
 * 影片（[kind]＝VIDEO，v1.4.0 起）：[videoUrl] 是 mp4 網址（簽章、會過期），[fullUrl]／[thumb] 是封面圖（縮圖用）。
 */
data class PostImage(
    val id: String,
    val host: String,
    val fullUrl: String? = null,
    val thumb: String? = null,
    val kind: MediaKind = MediaKind.IMAGE,
    val videoUrl: String? = null,
) {
    val isVideo: Boolean get() = kind == MediaKind.VIDEO
    /** 有沒有封面圖網址（Threads 影片沒有；IG 影片通常有 display_url）。 */
    val hasCover: Boolean get() = thumb != null || fullUrl != null
    /** 縮圖網址（用於預覽格狀清單）。 */
    val thumbUrl: String get() = thumb ?: fullUrl ?: "https://$host/$id=s1080"
    /** 原尺寸（未裁切）網址，優先使用。 */
    val originalUrl: String get() = fullUrl ?: "https://$host/$id=d"
    /** 備用的原尺寸網址（`=d` 失敗時使用；IG 沒有備用）。 */
    val fallbackUrl: String get() = fullUrl ?: "https://$host/$id=s0"
}
