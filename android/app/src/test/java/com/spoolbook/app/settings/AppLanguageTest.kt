package com.spoolbook.app.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppLanguageTest {
    @Test
    fun explicitLanguagesWinOverDeviceLocales() {
        assertEquals(AppLanguage.JAPANESE, AppLanguage.JAPANESE.resolve(listOf("en-US", "zh-TW")))
        assertEquals(AppLanguage.TRADITIONAL_CHINESE, AppLanguage.TRADITIONAL_CHINESE.resolve(listOf("ja-JP")))
        assertEquals(AppLanguage.SIMPLIFIED_CHINESE, AppLanguage.SIMPLIFIED_CHINESE.resolve(listOf("en-US")))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.ENGLISH.resolve(listOf("ja-JP")))
        assertNull(AppLanguage.SYSTEM.languageTag)
    }

    @Test
    fun systemLanguageHonoursScriptAndRegion() {
        assertEquals(AppLanguage.TRADITIONAL_CHINESE, AppLanguage.SYSTEM.resolve(listOf("zh-Hant-HK")))
        assertEquals(AppLanguage.TRADITIONAL_CHINESE, AppLanguage.SYSTEM.resolve(listOf("zh-TW")))
        assertEquals(AppLanguage.SIMPLIFIED_CHINESE, AppLanguage.SYSTEM.resolve(listOf("zh-Hans-CN")))
        assertEquals(AppLanguage.SIMPLIFIED_CHINESE, AppLanguage.SYSTEM.resolve(listOf("zh_CN")))
        assertEquals(AppLanguage.JAPANESE, AppLanguage.SYSTEM.resolve(listOf("ja-JP")))
    }

    @Test
    fun systemUsesFirstSupportedLocaleAndFallsBackToEnglish() {
        assertEquals(AppLanguage.JAPANESE, AppLanguage.SYSTEM.resolve(listOf("fr-FR", "ja-JP", "en-US")))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.SYSTEM.resolve(listOf("de-DE", "ko-KR")))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.SYSTEM.resolve(emptyList()))
    }

    @Test
    fun storageRoundTripsAndUnknownValuesFollowSystem() {
        AppLanguage.entries.forEach { assertEquals(it, AppLanguage.fromStorage(it.storageValue)) }
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromStorage(null))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromStorage("xx"))
    }
}
