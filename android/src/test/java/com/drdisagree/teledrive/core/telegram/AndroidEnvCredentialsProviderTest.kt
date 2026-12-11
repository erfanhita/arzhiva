package com.drdisagree.teledrive.core.telegram

import org.junit.Assert.assertNull
import org.junit.Test

class AndroidEnvCredentialsProviderTest {

    @Test
    fun `load always returns null so Android requires user-provided API credentials`() {
        assertNull(AndroidEnvCredentialsProvider().load())
    }
}
