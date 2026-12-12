package com.railhop.app

import com.railhop.app.domain.Booking
import com.railhop.app.domain.BookingRules
import com.railhop.app.domain.BookingStatus
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class BookingRulesTest {

    private fun booking(
        status: BookingStatus,
        inspectionDone: Boolean = false,
        sealCode: String = "",
        pickupOtp: String = "1234",
        deliveryOtp: String = "5678"
    ) = Booking(
        parcelId = "p1", tripId = "t1", senderId = "s1", carrierId = "c1",
        status = status, priceInr = 249, carrierEarningInr = 199, platformFeeInr = 50,
        sealCode = sealCode, pickupOtp = pickupOtp, deliveryOtp = deliveryOtp,
        inspectionDone = inspectionDone
    )

    @Test fun `happy path transitions are allowed`() {
        val path = listOf(
            BookingStatus.REQUESTED, BookingStatus.ACCEPTED,
            BookingStatus.PICKUP_SCHEDULED, BookingStatus.INSPECTED_SEALED,
            BookingStatus.PICKED_UP, BookingStatus.IN_TRANSIT,
            BookingStatus.ARRIVED, BookingStatus.DELIVERED, BookingStatus.RATED
        )
        path.zipWithNext().forEach { (from, to) ->
            assertTrue("$from -> $to", BookingRules.canTransition(from, to))
        }
    }

    @Test fun `skipping states is not allowed`() {
        assertFalse(BookingRules.canTransition(
            BookingStatus.REQUESTED, BookingStatus.DELIVERED))
        assertFalse(BookingRules.canTransition(
            BookingStatus.ACCEPTED, BookingStatus.PICKED_UP))
        assertFalse(BookingRules.canTransition(
            BookingStatus.PICKED_UP, BookingStatus.DELIVERED))
    }

    @Test fun `terminal states have no outgoing transitions`() {
        listOf(
            BookingStatus.RATED, BookingStatus.REJECTED,
            BookingStatus.CANCELLED, BookingStatus.EXPIRED
        ).forEach { terminal ->
            BookingStatus.entries.forEach { to ->
                assertFalse(BookingRules.canTransition(terminal, to))
            }
            assertFalse(BookingRules.isActive(terminal))
        }
    }

    @Test fun `pickup needs inspection seal and correct OTP`() {
        val ready = booking(
            BookingStatus.INSPECTED_SEALED, inspectionDone = true, sealCode = "RH-ABC123"
        )
        assertTrue(BookingRules.canConfirmPickup(ready, "1234"))
        assertFalse(BookingRules.canConfirmPickup(ready, "0000"))
        assertFalse(BookingRules.canConfirmPickup(
            ready.copy(inspectionDone = false), "1234"))
        assertFalse(BookingRules.canConfirmPickup(
            ready.copy(sealCode = ""), "1234"))
        assertFalse(BookingRules.canConfirmPickup(
            booking(BookingStatus.PICKUP_SCHEDULED, inspectionDone = true,
                sealCode = "RH-ABC123"), "1234"))
    }

    @Test fun `delivery needs arrival and correct OTP`() {
        val arrived = booking(BookingStatus.ARRIVED)
        assertTrue(BookingRules.canConfirmDelivery(arrived, "5678"))
        assertTrue(BookingRules.canConfirmDelivery(arrived, " 5678 "))
        assertFalse(BookingRules.canConfirmDelivery(arrived, "1234"))
        assertFalse(BookingRules.canConfirmDelivery(
            booking(BookingStatus.IN_TRANSIT), "5678"))
    }

    @Test fun `generated OTPs are four digits and seal codes are prefixed`() {
        val random = Random(42)
        repeat(100) {
            val otp = BookingRules.generateOtp(random)
            assertTrue(otp.length == 4 && otp.all { it.isDigit() })
        }
        val seal = BookingRules.generateSealCode(random)
        assertTrue(seal.startsWith("RH-") && seal.length == 9)
    }
}
