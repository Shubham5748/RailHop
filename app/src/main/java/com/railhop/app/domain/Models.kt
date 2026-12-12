package com.railhop.app.domain

import kotlinx.serialization.Serializable
import java.util.UUID

fun newId(): String = UUID.randomUUID().toString()
fun nowMs(): Long = System.currentTimeMillis()

enum class Role { SENDER, CARRIER, BOTH }
enum class VerificationKind { PHONE, COLLEGE_ID, GOVERNMENT_ID, TRAIN_TICKET }
enum class VerificationStatus { NOT_SUBMITTED, PENDING_REVIEW, VERIFIED, REJECTED }
enum class ParcelStatus { OPEN, MATCHED, CANCELLED, COMPLETED }
enum class TripStatus { OPEN, CANCELLED, COMPLETED }
enum class BookingStatus {
    REQUESTED, ACCEPTED, PICKUP_SCHEDULED, INSPECTED_SEALED, PICKED_UP,
    IN_TRANSIT, ARRIVED, DELIVERED, RATED, REJECTED, CANCELLED, EXPIRED, DISPUTED
}
enum class PaymentStatus { PENDING_COLLECTION, COLLECTED_HELD, RELEASED, REFUNDED }
enum class PayoutStatus { PENDING, PAID }
enum class DisputeStatus { OPEN, RESOLVED_REFUND, RESOLVED_RELEASE, RESOLVED_REJECTED }

@Serializable
data class Profile(
    val id: String = newId(),
    val name: String = "",
    val phone: String = "",
    val college: String = "",
    val city: String = "",
    val role: Role = Role.BOTH,
    val isTestData: Boolean = false,
    val createdAt: Long = nowMs()
)

@Serializable
data class Verification(
    val id: String = newId(),
    val profileId: String,
    val kind: VerificationKind,
    /** Reference/note only — never store real ID numbers in the app. */
    val reference: String = "",
    val status: VerificationStatus = VerificationStatus.PENDING_REVIEW,
    val reviewerNote: String = "",
    val updatedAt: Long = nowMs()
)

@Serializable
data class Parcel(
    val id: String = newId(),
    val senderId: String,
    val category: String,
    val description: String,
    val weightKg: Double,
    val dimensions: String = "",
    val declaredValueInr: Int = 0,
    val fromStation: String,
    val toStation: String,
    val date: String, // yyyy-MM-dd
    val receiverName: String,
    val receiverPhone: String,
    val contentsDeclared: Boolean = false,
    val prohibitedAcknowledged: Boolean = false,
    val priceInr: Int,
    val status: ParcelStatus = ParcelStatus.OPEN,
    val isTestData: Boolean = false,
    val createdAt: Long = nowMs()
)

@Serializable
data class Trip(
    val id: String = newId(),
    val carrierId: String,
    val trainNumber: String,
    val trainName: String = "",
    val fromStation: String,
    val toStation: String,
    val date: String,
    val departureTime: String = "",
    val arrivalTime: String = "",
    val coachSeat: String = "",
    val capacityKg: Double,
    val maxParcelValueInr: Int = 5000,
    val status: TripStatus = TripStatus.OPEN,
    val isTestData: Boolean = false,
    val createdAt: Long = nowMs()
)

@Serializable
data class Booking(
    val id: String = newId(),
    val parcelId: String,
    val tripId: String,
    val senderId: String,
    val carrierId: String,
    val status: BookingStatus = BookingStatus.REQUESTED,
    val priceInr: Int,
    val carrierEarningInr: Int,
    val platformFeeInr: Int,
    val paymentStatus: PaymentStatus = PaymentStatus.PENDING_COLLECTION,
    val sealCode: String = "",
    val pickupOtp: String = "",
    val deliveryOtp: String = "",
    val inspectionDone: Boolean = false,
    val meetPoint: String = "",
    val rejectReason: String = "",
    val isTestData: Boolean = false,
    val createdAt: Long = nowMs(),
    val updatedAt: Long = nowMs()
)

@Serializable
data class Message(
    val id: String = newId(),
    val bookingId: String,
    val senderProfileId: String,
    val text: String,
    val createdAt: Long = nowMs()
)

@Serializable
data class AppNotification(
    val id: String = newId(),
    val profileId: String,
    val title: String,
    val body: String,
    val bookingId: String = "",
    val read: Boolean = false,
    val createdAt: Long = nowMs()
)

@Serializable
data class Review(
    val id: String = newId(),
    val bookingId: String,
    val fromProfileId: String,
    val toProfileId: String,
    val stars: Int,
    val comment: String = "",
    val createdAt: Long = nowMs()
)

@Serializable
data class Dispute(
    val id: String = newId(),
    val bookingId: String,
    val raisedByProfileId: String,
    val reason: String,
    val status: DisputeStatus = DisputeStatus.OPEN,
    val resolutionNote: String = "",
    val createdAt: Long = nowMs()
)

@Serializable
data class Payout(
    val id: String = newId(),
    val bookingId: String,
    val carrierId: String,
    val amountInr: Int,
    val status: PayoutStatus = PayoutStatus.PENDING,
    val createdAt: Long = nowMs(),
    val paidAt: Long = 0L
)

/** Whole local database. Persisted as JSON via DataStore (see data layer). */
@Serializable
data class AppState(
    val profiles: List<Profile> = emptyList(),
    val activeProfileId: String = "",
    val verifications: List<Verification> = emptyList(),
    val parcels: List<Parcel> = emptyList(),
    val trips: List<Trip> = emptyList(),
    val bookings: List<Booking> = emptyList(),
    val messages: List<Message> = emptyList(),
    val notifications: List<AppNotification> = emptyList(),
    val reviews: List<Review> = emptyList(),
    val disputes: List<Dispute> = emptyList(),
    val payouts: List<Payout> = emptyList()
) {
    val activeProfile: Profile? get() = profiles.firstOrNull { it.id == activeProfileId }
    fun profile(id: String): Profile? = profiles.firstOrNull { it.id == id }
    fun parcel(id: String): Parcel? = parcels.firstOrNull { it.id == id }
    fun trip(id: String): Trip? = trips.firstOrNull { it.id == id }
    fun booking(id: String): Booking? = bookings.firstOrNull { it.id == id }

    fun verificationStatus(profileId: String, kind: VerificationKind): VerificationStatus =
        verifications.filter { it.profileId == profileId && it.kind == kind }
            .maxByOrNull { it.updatedAt }?.status ?: VerificationStatus.NOT_SUBMITTED

    fun isVerifiedCarrier(profileId: String): Boolean =
        verificationStatus(profileId, VerificationKind.COLLEGE_ID) == VerificationStatus.VERIFIED &&
            verificationStatus(profileId, VerificationKind.GOVERNMENT_ID) == VerificationStatus.VERIFIED

    fun ratingOf(profileId: String): Double {
        val mine = reviews.filter { it.toProfileId == profileId }
        return if (mine.isEmpty()) 0.0 else mine.sumOf { it.stars }.toDouble() / mine.size
    }

    fun completedDeliveries(profileId: String): Int =
        bookings.count {
            it.carrierId == profileId &&
                (it.status == BookingStatus.DELIVERED || it.status == BookingStatus.RATED)
        }
}

object Stations {
    val all = listOf(
        "Lucknow Jn (LKO)", "Lucknow Charbagh (LKO)", "Delhi Jn (DLI)",
        "New Delhi (NDLS)", "Anand Vihar (ANVT)", "Ghaziabad (GZB)",
        "Kanpur Central (CNB)", "Prayagraj Jn (PRYJ)"
    )
    val categories = listOf(
        "Documents", "Clothes", "Books", "Charger / accessories",
        "Small electronics", "Dry food / sweets", "Gift", "Other personal item"
    )
    val prohibited = listOf(
        "Cash or jewellery", "Medicines", "Alcohol", "Flammable items / fuel",
        "Weapons", "Illegal goods", "Live animals", "Anything not declared"
    )
}
