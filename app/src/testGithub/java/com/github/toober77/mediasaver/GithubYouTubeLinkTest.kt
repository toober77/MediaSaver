package com.github.toober77.mediasaver

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** github flavor：YouTube 社群貼文連結仍可辨識。 */
class GithubYouTubeLinkTest {
    private val id = "UgkxruCFoMbuqHeiXLzDnT2c3GPDomU4aju5"

    @Test fun platformDetectionIncludesYouTube() {
        val yt = LinkParser.parse("https://www.youtube.com/post/$id?si=x")
        assertTrue(yt is Link.FlavorLink)
        assertEquals(id, (yt as Link.FlavorLink).platformId)
        assertEquals(id, yt.filePrefix)
        assertEquals("https://www.youtube.com/post/$id", yt.canonicalUrl)
        assertEquals("${id}_2.png", ImageSaver.fileName(yt.filePrefix, 2, "png"))
        assertTrue(LinkParser.parse("https://www.instagram.com/p/DA4eKVWJTTT/") is Link.Instagram)
    }

    @Test fun youtubeStillWorksWhenTextAlsoMentionsNothingElse() {
        val yt = LinkParser.parse("看 https://youtu.be/post/$id !")
        assertEquals(id, (yt as Link.FlavorLink).platformId)
    }

    @Test fun extractUrlKeepsSharedYouTubeUrl() {
        assertEquals("https://www.youtube.com/post/$id?si=Q1w2E3", LinkParser.extractUrl("看看這則貼文 https://www.youtube.com/post/$id?si=Q1w2E3 好好看！"))
    }
}
