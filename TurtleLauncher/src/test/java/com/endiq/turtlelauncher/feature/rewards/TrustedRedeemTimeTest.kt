package com.endiq.turtlelauncher.feature.rewards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class TrustedRedeemTimeTest {
    @Test
    fun parsesStandardHttpsDateHeader() {
        assertEquals(
            Instant.parse("2027-03-31T11:00:00Z"),
            TrustedRedeemTime.parseHttpDate("Wed, 31 Mar 2027 11:00:00 GMT"),
        )
    }

    @Test
    fun temporaryDateOverrideIncludesJanuaryFifthInCampaignTimezone() {
        assertTrue(
            TrustedRedeemTime.isTemporaryDateOverrideActive(
                Instant.parse("2027-01-05T10:59:59Z"), "Pacific/Auckland",
            ),
        )
        assertFalse(
            TrustedRedeemTime.isTemporaryDateOverrideActive(
                Instant.parse("2027-01-05T11:00:00Z"), "Pacific/Auckland",
            ),
        )
    }

    @Test
    fun respectsInclusiveNewZealandCampaignDatesAcrossUtcMidnight() {
        assertFalse(
            TrustedRedeemTime.isInInclusiveWindow(
                Instant.parse("2027-03-31T10:59:59Z"), "Pacific/Auckland", "2027-04-01", "2027-04-01",
            ),
        )
        assertTrue(
            TrustedRedeemTime.isInInclusiveWindow(
                Instant.parse("2027-03-31T11:00:00Z"), "Pacific/Auckland", "2027-04-01", "2027-04-01",
            ),
        )
        assertTrue(
            TrustedRedeemTime.isInInclusiveWindow(
                Instant.parse("2027-04-01T10:59:59Z"), "Pacific/Auckland", "2027-04-01", "2027-04-01",
            ),
        )
        assertFalse(
            TrustedRedeemTime.isInInclusiveWindow(
                Instant.parse("2027-04-01T11:00:00Z"), "Pacific/Auckland", "2027-04-01", "2027-04-01",
            ),
        )
    }
}
