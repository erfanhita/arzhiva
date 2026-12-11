package com.drdisagree.teledrive.desktop.telegram

import com.drdisagree.teledrive.core.files.AppStoragePaths
import java.io.File
import java.nio.file.Files
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class DesktopEnvCredentialsProviderTest {

    private val tempDir: File = Files.createTempDirectory("env-test").toFile()

    @After
    fun tearDown() {
        tempDir.deleteRecursively()
        System.clearProperty("arzhiva.env.file")
    }

    @Test
    fun `loads TELEGRAM_API_ID and TELEGRAM_API_HASH from local env file`() {
        val envFile = File(tempDir, ".env").apply {
            writeText(
                """
                TELEGRAM_API_ID=246810
                TELEGRAM_API_HASH=00112233445566778899aabbccddeeff
                """.trimIndent()
            )
        }
        System.setProperty("arzhiva.env.file", envFile.absolutePath)

        val paths = object : AppStoragePaths {
            override val filesDir: File = tempDir
            override val cacheDir: File = tempDir
            override val externalCacheDir: File? = null
            override val externalStorageRoot: File? = null
        }
        val credentials = DesktopEnvCredentialsProvider(paths).load()
        assertNotNull(credentials)
        assertEquals(246810, credentials?.apiId)
        assertEquals("00112233445566778899aabbccddeeff", credentials?.apiHash)
    }
}
