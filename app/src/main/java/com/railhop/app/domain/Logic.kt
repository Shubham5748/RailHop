package com.railhop.app.domain

import kotlin.math.roundToInt
import kotlin.random.Random

/** Fixed student pricing. Carrier receives 80%, platform keeps 20%. */
object Pricing {
    const val MAX_WEIGHT_KG = 5.0

    fun priceInr(weightKg: Double): Int? = when {
        weightKg <= 0.0 || weightKg > MAX_WEIGHT_KG -> null
        weightKg <= 1.0 -> 149
        weightKg <= 3.0 -> 249
        else -> 349
    }

    fun carrierEarningInr(priceInr: Int): Int = (priceInr * 0.80).roundToInt()
    fun platformFeeInr(priceInr: Int): Int = priceInr - carrierEarningInr(priceInr)
}

/** Route/date/capacity matching between open parcels and open carrier trips. */
object Matching {

    private fun cityOf(station: String): String = when {
        station.contains("Lucknow", true) -> "LUCKNOW"
        station.contains("Delhi", true) || station.contains("Anand Vihar", true) -> "DELHI"
        station.contains("Ghaziabad", true) -> "GHAZIABAD"
        station.contains("Kanpur", true) -> "KANPUR"
        station.contains("Prayagraj", true) -> "PRAYAGRAJ"
        else -> station.trim().uppercase()
    }

    /** Delhi and Ghaziabad are treated as one destination cluster for matching. */
    private fun cluster(city: String): String =
        if (city == "DELHI" || city == "GHAZIABAD") "DELHI_NCR" else city

    fun routeMatches(parcel: Parcel, trip: Trip): Boolean =
        cluster(cityOf(parcel.fromStation)) == cluster(cityOf(trip.fromStation)) &&
            cluster(cityOf(parcel.toStation)) == cluster(cityOf(trip.toStation))

    fun tripFitsParcel(parcel: Parcel, trip: Trip): Boolean =
        trip.status == TripStatus.OPEN &&
            parcel.status == ParcelStatus.OPEN &&
            trip.carrierId != parcel.senderId &&
            trip.date == parcel.date &&
            routeMatches(parcel, trip) &&
            trip.capacityKg >= parcel.weightKg &&
            parcel.declaredValueInr <= trip.maxParcelValueInr

    fun matchingTrips(parcel: Parcel, trips: List<Trip>): List<Trip> =
        trips.filter { tripFitsParcel(parcel, it) }
            .sortedWith(compareBy({ it.departureTime.ifBlank { "99:99" } }, { it.createdAt }))

    fun matchingParcels(trip: Trip, parcels: List<Parcel>): List<Parcel> =
        parcels.filter { tripFitsParcel(it, trip) }
            .sortedByDescending { it.createdAt }
}

/** Booking lifecycle rules and OTP handling. Pure logic, unit-tested. */
object BookingRules {

    private val transitions: Map<BookingStatus, Set<BookingStatus>> = mapOf(
        BookingStatus.REQUESTED to setOf(
            BookingStatus.ACCEPTED, BookingStatus.REJECTED,
            BookingStatus.CANCELLED, BookingStatus.EXPIRED
        ),
        BookingStatus.ACCEPTED to setOf(
            BookingStatus.PICKUP_SCHEDULED, BookingStatus.CANCELLED, BookingStatus.DISPUTED
        ),
        BookingStatus.PICKUP_SCHEDULED to setOf(
            BookingStatus.INSPECTED_SEALED, BookingStatus.CANCELLED, BookingStatus.DISPUTED
        ),
        BookingStatus.INSPECTED_SEALED to setOf(
            BookingStatus.PICKED_UP, BookingStatus.DISPUTED
        ),
        BookingStatus.PICKED_UP to setOf(BookingStatus.IN_TRANSIT, BookingStatus.DISPUTED),
        BookingStatus.IN_TRANSIT to setOf(BookingStatus.ARRIVED, BookingStatus.DISPUTED),
        BookingStatus.ARRIVED to setOf(BookingStatus.DELIVERED, BookingStatus.DISPUTED),
        BookingStatus.DELIVERED to setOf(BookingStatus.RATED, BookingStatus.DISPUTED),
        BookingStatus.DISPUTED to setOf(BookingStatus.DELIVERED, BookingStatus.CANCELLED),
        BookingStatus.RATED to emptySet(),
        BookingStatus.REJECTED to emptySet(),
        BookingStatus.CANCELLED to emptySet(),
        BookingStatus.EXPIRED to emptySet()
    )

    fun canTransition(from: BookingStatus, to: BookingStatus): Boolean =
        transitions[from]?.contains(to) == true

    fun isActive(status: BookingStatus): Boolean = status !in setOf(
        BookingStatus.RATED, BookingStatus.REJECTED,
        BookingStatus.CANCELLED, BookingStatus.EXPIRED
    )

    fun generateOtp(random: Random = Random.Default): String =
        (1000 + random.nextInt(9000)).toString()

    fun generateSealCode(random: Random = Random.Default): String {
        val chars = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"
        return "RH-" + (1..6).map { chars[random.nextInt(chars.length)] }.joinToString("")
    }

    fun otpMatches(expected: String, entered: String): Boolean =
        expected.isNotBlank() && expected == entered.trim()

    /**
     * Pickup can only complete after open-box inspection + sealing,
     * with the sender's pickup OTP.
     */
    fun canConfirmPickup(booking: Booking, enteredOtp: String): Boolean =
        booking.status == BookingStatus.INSPECTED_SEALED &&
            booking.inspectionDone &&
            booking.sealCode.isNotBlank() &&
            otpMatches(booking.pickupOtp, enteredOtp)

    /** Delivery completes only after arrival, with the receiver's delivery OTP. */
    fun canConfirmDelivery(booking: Booking, enteredOtp: String): Boolean =
        booking.status == BookingStatus.ARRIVED &&
            otpMatches(booking.deliveryOtp, enteredOtp)

    fun statusLabel(status: BookingStatus): String = when (status) {
        BookingStatus.REQUESTED -> "Requested"
        BookingStatus.ACCEPTED -> "Accepted"
        BookingStatus.PICKUP_SCHEDULED -> "Pickup scheduled"
        BookingStatus.INSPECTED_SEALED -> "Inspected & sealed"
        BookingStatus.PICKED_UP -> "Picked up"
        BookingStatus.IN_TRANSIT -> "In transit"
        BookingStatus.ARRIVED -> "Arrived"
        BookingStatus.DELIVERED -> "Delivered"
        BookingStatus.RATED -> "Completed"
        BookingStatus.REJECTED -> "Rejected"
        BookingStatus.CANCELLED -> "Cancelled"
        BookingStatus.EXPIRED -> "Expired"
        BookingStatus.DISPUTED -> "Disputed"
    }
}
