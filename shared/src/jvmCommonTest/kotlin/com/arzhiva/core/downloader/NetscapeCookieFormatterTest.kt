package com.arzhiva.core.downloader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NetscapeCookieFormatterTest {

    @Test
    fun `formatFromDomainCookies generates valid Netscape file with auth cookie detection`() {
        val output = NetscapeCookieFormatter.formatFromDomainCookies(
            mapOf(
                "https://www.youtube.com" to "VISITOR_INFO1_LIVE=abc123; LOGIN_INFO=secret_login_val; SAPISID=sapi_val",
                "https://accounts.google.com" to "SID=sid_val; HSID=hsid_val"
            )
        )
        assertTrue(output.startsWith("# Netscape HTTP Cookie File\n"))
        assertTrue(output.contains(".youtube.com\tTRUE\t/\tTRUE\t"))
        assertTrue(output.contains(".google.com\tTRUE\t/\tFALSE\t"))
        assertFalse(output.contains(".www.youtube.com"))
        assertFalse(output.contains(".accounts.google.com"))
        assertTrue(output.contains("\tLOGIN_INFO\tsecret_login_val"))
        assertTrue(output.contains("\tSAPISID\tsapi_val"))
        assertTrue(NetscapeCookieFormatter.hasYouTubeAuthCookies(output))
    }

    @Test
    fun `normalizeAndValidateNetscape deduplicates youtube and google subdomains`() {
        val raw = """
            # Netscape HTTP Cookie File
            .www.youtube.com	TRUE	/	TRUE	2147483647	SAPISID	old_sapi
            .m.youtube.com	TRUE	/	TRUE	2147483647	SAPISID	new_sapi
            .youtube.com	TRUE	/	TRUE	2147483647	LOGIN_INFO	login_val
            .accounts.google.com	TRUE	/	TRUE	2147483647	SID	old_sid
            .google.com	TRUE	/	TRUE	2147483647	SID	new_sid
        """.trimIndent()
        val normalized = NetscapeCookieFormatter.normalizeAndValidateNetscape(raw)
        assertNotNull(normalized)
        val lines = normalized!!.lineSequence().filter { !it.startsWith("#") && it.isNotBlank() }.toList()
        assertEquals(3, lines.size)
        assertTrue(lines.any { it.startsWith(".youtube.com\t") && it.endsWith("\tSAPISID\tnew_sapi") })
        assertTrue(lines.any { it.startsWith(".youtube.com\t") && it.endsWith("\tLOGIN_INFO\tlogin_val") })
        assertTrue(lines.any { it.startsWith(".google.com\t") && it.endsWith("\tSID\tnew_sid") })
    }

    @Test
    fun `hasYouTubeAuthCookies rejects non-auth cookies and garbage`() {
        val onlyVisitor = NetscapeCookieFormatter.formatFromDomainCookies(
            mapOf("https://www.youtube.com" to "VISITOR_INFO1_LIVE=abc; PREF=f1=50000000")
        )
        assertFalse(NetscapeCookieFormatter.hasYouTubeAuthCookies(onlyVisitor))
        assertNull(NetscapeCookieFormatter.normalizeAndValidateNetscape("not a cookies file"))
        assertNull(NetscapeCookieFormatter.normalizeAndValidateNetscape(onlyVisitor))
    }

    @Test
    fun `normalizeAndValidateNetscape preserves HttpOnly and valid Netscape lines`() {
        val raw = """
            # Netscape HTTP Cookie File
            #HttpOnly_.youtube.com	TRUE	/	TRUE	2147483647	LOGIN_INFO	abc123
            .google.com	TRUE	/	FALSE	2147483647	SID	xyz789
        """.trimIndent()
        val normalized = NetscapeCookieFormatter.normalizeAndValidateNetscape(raw)
        assertNotNull(normalized)
        assertEquals(true, normalized!!.contains("#HttpOnly_.youtube.com"))
        assertTrue(NetscapeCookieFormatter.hasYouTubeAuthCookies(normalized))
    }
}
