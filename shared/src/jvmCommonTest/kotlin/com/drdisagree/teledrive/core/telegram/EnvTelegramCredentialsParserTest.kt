package com.drdisagree.teledrive.core.telegram

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class EnvTelegramCredentialsParserTest {

    @Test
    fun `parses valid env content with comments and quotes`() {
        val raw = """
            # Local Telegram credentials
            TELEGRAM_API_ID=1234567
            export TELEGRAM_API_HASH="0123456789abcdef0123456789abcdef"
        """.trimIndent()

        val parsed = EnvTelegramCredentialsParser.parse(raw)
        assertNotNull(parsed)
        assertEquals(1234567, parsed?.apiId)
        assertEquals("0123456789abcdef0123456789abcdef", parsed?.apiHash)
        assertFalse(parsed.toString().contains("1234567"))
        assertFalse(parsed.toString().contains("0123456789abcdef"))
    }

    @Test
    fun `returns null when id or hash is invalid`() {
        assertNull(EnvTelegramCredentialsParser.parse("TELEGRAM_API_ID=0\nTELEGRAM_API_HASH=0123456789abcdef"))
        assertNull(EnvTelegramCredentialsParser.parse("TELEGRAM_API_ID=12345\nTELEGRAM_API_HASH=short"))
        assertNull(EnvTelegramCredentialsParser.parse(""))
    }
}
