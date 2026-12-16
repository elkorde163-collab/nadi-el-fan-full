package com.example

import com.example.core.ArabicStrings
import com.example.core.EnglishStrings
import com.example.model.AchievementCatalog
import com.example.model.GiftCatalog
import com.example.model.UserProfile
import com.example.model.Wallet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NadiElFanUnitTest {

    @Test
    fun `bilingual strings provide Arabic RTL and English LTR copy`() {
        assertFalse(EnglishStrings.isArabic)
        assertTrue(ArabicStrings.isArabic)
        assertEquals("NADI EL FAN", EnglishStrings.appTitle)
        assertEquals("نادي الفن", EnglishStrings.appArabicTitle)
        assertEquals("نادي الفن", ArabicStrings.appTitle)
        assertTrue(ArabicStrings.createVoiceRoom.isNotBlank())
        assertTrue(EnglishStrings.createVoiceRoom.isNotBlank())
    }

    @Test
    fun `privacy search and room dialog copy exists in both languages`() {
        assertTrue(EnglishStrings.searchPrivacyHint.isNotBlank())
        assertTrue(ArabicStrings.searchPrivacyHint.isNotBlank())
        assertTrue(EnglishStrings.searchNoResults.isNotBlank())
        assertTrue(ArabicStrings.searchNoResults.isNotBlank())
        assertTrue(EnglishStrings.exitRoomTitle.isNotBlank())
        assertTrue(ArabicStrings.exitRoomTitle.isNotBlank())
        assertTrue(EnglishStrings.roomDetails.isNotBlank())
        assertTrue(ArabicStrings.roomDetails.isNotBlank())
    }

    @Test
    fun `gift catalog and wallet test defaults match luxury spec`() {
        val wallet = Wallet(userId = "user1")
        assertEquals(12500L, wallet.coins)
        assertEquals(8, GiftCatalog.items.size)
        assertTrue(GiftCatalog.items.all { it.cost > 0L && it.nameEn.isNotBlank() && it.nameAr.isNotBlank() })
        assertTrue(AchievementCatalog.all.isNotEmpty())
    }

    @Test
    fun `user profile defaults to safe private-by-intent metadata`() {
        val profile = UserProfile(userId = "u1", publicId = "NF123456", username = "Layla")
        assertEquals("STANDARD", profile.membershipTier)
        assertEquals("PUBLIC", profile.visibility)
        assertTrue(profile.publicId.startsWith("NF"))
    }
}
