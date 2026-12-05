package com.endiq.turtlelauncher.launch.horizon

import com.endiq.turtlelauncher.feature.accounts.AccountType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HorizonAccountPolicyTest {
    @Test
    fun `microsoft accounts use msa sessions`() {
        assertEquals(
            HorizonAccountPolicy.MICROSOFT,
            HorizonAccountPolicy.provider(AccountType.MICROSOFT.type, null, offline = false),
        )
    }

    @Test
    fun `elyby other login uses ely sessions`() {
        assertEquals(
            HorizonAccountPolicy.ELY_BY,
            HorizonAccountPolicy.provider("ely.by", "https://authserver.ely.by", offline = false),
        )
        assertEquals(
            HorizonAccountPolicy.ELY_BY,
            HorizonAccountPolicy.provider("Custom", "https://authserver.ely.by", offline = false),
        )
    }

    @Test
    fun `other authlib providers are not mislabeled as elyby`() {
        assertEquals(
            HorizonAccountPolicy.LOCAL,
            HorizonAccountPolicy.provider("LittleSkin", "https://littleskin.cn", offline = false),
        )
        assertEquals(
            HorizonAccountPolicy.LOCAL,
            HorizonAccountPolicy.provider("Custom", "https://auth.example.invalid", offline = false),
        )
        assertEquals(
            HorizonAccountPolicy.LOCAL,
            HorizonAccountPolicy.provider("Custom", "https://littleskin.cn/ely.by-proxy", offline = false),
        )
        assertEquals(
            HorizonAccountPolicy.LOCAL,
            HorizonAccountPolicy.provider("ely.by", "https://custom.example.invalid", offline = false),
        )
    }

    @Test
    fun `offline launch overrides every saved provider`() {
        assertEquals(
            HorizonAccountPolicy.LOCAL,
            HorizonAccountPolicy.provider(AccountType.MICROSOFT.type, null, offline = true),
        )
        assertEquals(
            HorizonAccountPolicy.LOCAL,
            HorizonAccountPolicy.provider("ely.by", "https://authserver.ely.by", offline = true),
        )
    }

    @Test
    fun `other login detection ignores empty placeholders`() {
        assertFalse(HorizonAccountPolicy.isOtherLogin(null))
        assertFalse(HorizonAccountPolicy.isOtherLogin(""))
        assertFalse(HorizonAccountPolicy.isOtherLogin("0"))
        assertTrue(HorizonAccountPolicy.isOtherLogin("https://auth.example.invalid"))
    }
}
