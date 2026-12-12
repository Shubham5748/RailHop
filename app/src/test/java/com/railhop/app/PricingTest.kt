package com.railhop.app

import com.railhop.app.domain.Pricing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PricingTest {

    @Test fun `up to 1 kg costs 149`() {
        assertEquals(149, Pricing.priceInr(0.2))
        assertEquals(149, Pricing.priceInr(1.0))
    }

    @Test fun `1 to 3 kg costs 249`() {
        assertEquals(249, Pricing.priceInr(1.01))
        assertEquals(249, Pricing.priceInr(3.0))
    }

    @Test fun `3 to 5 kg costs 349`() {
        assertEquals(349, Pricing.priceInr(3.01))
        assertEquals(349, Pricing.priceInr(5.0))
    }

    @Test fun `invalid weights are rejected`() {
        assertNull(Pricing.priceInr(0.0))
        assertNull(Pricing.priceInr(-1.0))
        assertNull(Pricing.priceInr(5.01))
    }

    @Test fun `carrier gets 80 percent and platform 20 percent`() {
        assertEquals(119, Pricing.carrierEarningInr(149))
        assertEquals(30, Pricing.platformFeeInr(149))
        assertEquals(199, Pricing.carrierEarningInr(249))
        assertEquals(50, Pricing.platformFeeInr(249))
        assertEquals(279, Pricing.carrierEarningInr(349))
        assertEquals(70, Pricing.platformFeeInr(349))
        // Split always adds back up to the price.
        listOf(149, 249, 349).forEach {
            assertEquals(it, Pricing.carrierEarningInr(it) + Pricing.platformFeeInr(it))
        }
    }
}
