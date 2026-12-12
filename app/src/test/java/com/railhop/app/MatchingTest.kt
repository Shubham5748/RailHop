package com.railhop.app

import com.railhop.app.domain.Matching
import com.railhop.app.domain.Parcel
import com.railhop.app.domain.ParcelStatus
import com.railhop.app.domain.Trip
import com.railhop.app.domain.TripStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchingTest {

    private fun parcel(
        senderId: String = "sender1", weight: Double = 2.0, value: Int = 1000,
        from: String = "Lucknow Jn (LKO)", to: String = "Ghaziabad (GZB)",
        date: String = "2026-12-20", status: ParcelStatus = ParcelStatus.OPEN
    ) = Parcel(
        senderId = senderId, category = "Documents", description = "Papers",
        weightKg = weight, declaredValueInr = value, fromStation = from,
        toStation = to, date = date, receiverName = "R", receiverPhone = "9999999999",
        contentsDeclared = true, prohibitedAcknowledged = true, priceInr = 249,
        status = status
    )

    private fun trip(
        carrierId: String = "carrier1", capacity: Double = 4.0, maxValue: Int = 5000,
        from: String = "Lucknow Charbagh (LKO)", to: String = "New Delhi (NDLS)",
        date: String = "2026-12-20", status: TripStatus = TripStatus.OPEN,
        departure: String = "07:00"
    ) = Trip(
        carrierId = carrierId, trainNumber = "12004", fromStation = from,
        toStation = to, date = date, departureTime = departure,
        capacityKg = capacity, maxParcelValueInr = maxValue, status = status
    )

    @Test fun `delhi and ghaziabad match as one cluster`() {
        assertTrue(Matching.tripFitsParcel(parcel(), trip()))
    }

    @Test fun `reverse route does not match`() {
        assertFalse(
            Matching.tripFitsParcel(
                parcel(),
                trip(from = "New Delhi (NDLS)", to = "Lucknow Jn (LKO)")
            )
        )
    }

    @Test fun `different date does not match`() {
        assertFalse(Matching.tripFitsParcel(parcel(), trip(date = "2026-12-21")))
    }

    @Test fun `insufficient capacity does not match`() {
        assertFalse(Matching.tripFitsParcel(parcel(weight = 4.5), trip(capacity = 4.0)))
        assertTrue(Matching.tripFitsParcel(parcel(weight = 4.0), trip(capacity = 4.0)))
    }

    @Test fun `declared value above carrier limit does not match`() {
        assertFalse(Matching.tripFitsParcel(parcel(value = 6000), trip(maxValue = 5000)))
    }

    @Test fun `own parcel does not match own trip`() {
        assertFalse(
            Matching.tripFitsParcel(
                parcel(senderId = "same"), trip(carrierId = "same")
            )
        )
    }

    @Test fun `closed parcel or trip does not match`() {
        assertFalse(Matching.tripFitsParcel(parcel(status = ParcelStatus.CANCELLED), trip()))
        assertFalse(Matching.tripFitsParcel(parcel(), trip(status = TripStatus.CANCELLED)))
    }

    @Test fun `matching trips sorted by departure time`() {
        val late = trip(carrierId = "c2", departure = "15:00")
        val early = trip(carrierId = "c1", departure = "06:30")
        val result = Matching.matchingTrips(parcel(), listOf(late, early))
        assertEquals(listOf("c1", "c2"), result.map { it.carrierId })
    }
}
