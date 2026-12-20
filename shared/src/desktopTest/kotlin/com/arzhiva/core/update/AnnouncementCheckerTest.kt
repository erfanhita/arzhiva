package com.arzhiva.core.update

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnnouncementCheckerTest {

    private val sampleFeed = """
        {
          "schemaVersion": 1,
          "announcements": [
            {
              "id": "inactive-msg",
              "active": false,
              "title": { "fa": "غیرفعال", "en": "Inactive" },
              "body": { "fa": "بدنه", "en": "Body" }
            },
            {
              "id": "expired-msg",
              "active": true,
              "expiresAt": "2020-01-01T00:00:00Z",
              "title": { "fa": "منقضی", "en": "Expired" },
              "body": { "fa": "بدنه", "en": "Body" }
            },
            {
              "id": "bazaar-only",
              "active": true,
              "channels": ["bazaar"],
              "title": { "fa": "فقط بازار", "en": "Bazaar Only" },
              "body": { "fa": "پیام اختصاصی بازار", "en": "Exclusive to Bazaar" }
            },
            {
              "id": "future-ver",
              "active": true,
              "minVersion": "3.0.0",
              "title": { "fa": "نسخه آینده", "en": "Future" },
              "body": { "fa": "بدنه", "en": "Body" }
            },
            {
              "id": "unsafe-url",
              "active": true,
              "channels": ["direct"],
              "title": { "fa": "لینک ناامن", "en": "Unsafe" },
              "body": { "fa": "متن تست", "en": "Test body" },
              "ctaLabel": { "fa": "باز کن", "en": "Open" },
              "actionUrl": { "fa": "http://insecure.example.com", "en": "javascript:alert(1)" }
            },
            {
              "id": "welcome-v2",
              "active": true,
              "channels": ["all"],
              "minVersion": "1.0.0",
              "maxVersion": "2.9.9",
              "expiresAt": "2027-02-28T23:59:59Z",
              "title": { "fa": "خوش آمدید", "en": "Welcome" },
              "body": { "fa": "پیام فارسی", "en": "English body" },
              "ctaLabel": { "fa": "مشاهده", "en": "View" },
              "actionUrl": { "fa": "https://erfanhita.com/fa/projects/arzhiva/", "en": "https://erfanhita.com/projects/arzhiva/" }
            }
          ]
        }
    """.trimIndent()

    @Test
    fun `picks matching active announcement in Persian and English`() = runBlocking {
        val checker = AnnouncementChecker(
            currentVersion = "2.0.0",
            storeChannel = "myket",
            nowMillisProvider = { 1797790000000L },
            httpFetcher = { _, _ -> sampleFeed }
        )

        val fa = checker.nextActiveAnnouncement(languageCode = "fa")
        assertNotNull(fa)
        assertEquals("welcome-v2", fa!!.id)
        assertEquals("خوش آمدید", fa.title)
        assertEquals("پیام فارسی", fa.body)
        assertEquals("مشاهده", fa.ctaLabel)
        assertEquals("https://erfanhita.com/fa/projects/arzhiva/", fa.actionUrl)

        val en = checker.nextActiveAnnouncement(languageCode = "en")
        assertNotNull(en)
        assertEquals("Welcome", en!!.title)
        assertEquals("https://erfanhita.com/projects/arzhiva/", en.actionUrl)
    }

    @Test
    fun `filters by channel and respects dismissedIds`() = runBlocking {
        val bazaarChecker = AnnouncementChecker(
            currentVersion = "2.0.0",
            storeChannel = "bazaar",
            nowMillisProvider = { 1797790000000L },
            httpFetcher = { _, _ -> sampleFeed }
        )
        val first = bazaarChecker.nextActiveAnnouncement("fa")
        assertEquals("bazaar-only", first?.id)

        val afterDismiss = bazaarChecker.nextActiveAnnouncement("fa", dismissedIds = setOf("bazaar-only"))
        assertEquals("welcome-v2", afterDismiss?.id)

        val noneLeft = bazaarChecker.nextActiveAnnouncement("fa", dismissedIds = setOf("bazaar-only", "welcome-v2"))
        assertNull(noneLeft)
    }

    @Test
    fun `drops unsafe non-https action URLs and cta label`() = runBlocking {
        val directChecker = AnnouncementChecker(
            currentVersion = "2.0.0",
            storeChannel = "direct",
            nowMillisProvider = { 1797790000000L },
            httpFetcher = { _, _ -> sampleFeed }
        )
        val msg = directChecker.nextActiveAnnouncement("fa")
        assertEquals("unsafe-url", msg?.id)
        assertNull(msg?.actionUrl)
        assertNull(msg?.ctaLabel)
    }

    @Test
    fun `falls back to GitHub raw URL when primary site fails`() = runBlocking {
        val calls = mutableListOf<String>()
        val checker = AnnouncementChecker(
            currentVersion = "2.0.0",
            storeChannel = "myket",
            nowMillisProvider = { 1797790000000L },
            httpFetcher = { url, _ ->
                calls.add(url)
                if (url == AnnouncementChecker.DEFAULT_SITE_URL) {
                    throw RuntimeException("timeout")
                }
                sampleFeed
            }
        )
        val msg = checker.nextActiveAnnouncement("fa")
        assertEquals("welcome-v2", msg?.id)
        assertEquals(2, calls.size)
        assertTrue(calls[0] == AnnouncementChecker.DEFAULT_SITE_URL)
        assertTrue(calls[1] == AnnouncementChecker.DEFAULT_GITHUB_RAW_URL)
    }
}
