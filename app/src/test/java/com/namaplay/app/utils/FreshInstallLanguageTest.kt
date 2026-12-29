package com.namaplay.app.utils

import org.junit.Assert.assertEquals
import org.junit.Test

class FreshInstallLanguageTest {
    @Test
    fun `Persian device defaults to Persian`() {
        assertEquals("fa", LanguageUtils.freshInstallLanguage("fa"))
        assertEquals("fa", LanguageUtils.freshInstallLanguage("FA"))
    }

    @Test
    fun `other devices default to English`() {
        assertEquals("en", LanguageUtils.freshInstallLanguage("en"))
        assertEquals("en", LanguageUtils.freshInstallLanguage("ar"))
        assertEquals("en", LanguageUtils.freshInstallLanguage(null))
    }
}
