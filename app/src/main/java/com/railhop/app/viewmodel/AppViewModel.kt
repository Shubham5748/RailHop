package com.railhop.app.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.railhop.app.data.LocalRailHopRepository
import com.railhop.app.data.RailHopRepository
import com.railhop.app.domain.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val repository: RailHopRepository = LocalRailHopRepository(app)

    private val _state = MutableStateFlow(AppState())
    val state: StateFlow<AppState> = _state.asStateFlow()

    private val _loaded = MutableStateFlow(false)
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    init {
        viewModelScope.launch {
            repository.observeState().collect {
                _state.value = it
                _loaded.value = true
            }
        }
    }

    private fun mutate(transform: (AppState) -> AppState) {
        // Optimistic local update for instant UI, then persist.
        _state.value = transform(_state.value)
        viewModelScope.launch { repository.update(transform) }
    }

    private fun notify(
        s: AppState, profileId: String, title: String, body: String, bookingId: String = ""
    ): AppState = if (profileId.isBlank()) s else s.copy(
        notifications = listOf(
            AppNotification(profileId = profileId, title = title, body = body, bookingId = bookingId)
        ) + s.notifications
    )

    // ---- Profiles -------------------------------------------------------

    fun saveProfile(profile: Profile) = mutate { s ->
        val exists = s.profiles.any { it.id == profile.id }
        s.copy(
            profiles = if (exists) s.profiles.map { if (it.id == profile.id) profile else it }
            else s.profiles + profile,
            activeProfileId = profile.id
        )
    }

    fun switchProfile(profileId: String) = mutate { it.copy(activeProfileId = profileId) }

    fun deleteProfile(profileId: String) = mutate { s ->
        s.copy(
            profiles = s.profiles.filterNot { it.id == profileId },
            activeProfileId = if (s.activeProfileId == profileId)
                s.profiles.firstOrNull { it.id != profileId }?.id ?: "" else s.activeProfileId
        )
    }

    // ---- Verification (manual review) -----------------------------------

    fun submitVerification(profileId: String, kind: VerificationKind, reference: String) =
        mutate { s ->
            s.copy(
                verifications = s.verifications.filterNot {
                    it.profileId == profileId && it.kind == kind &&
                        it.status == VerificationStatus.PENDING_REVIEW
                } + Verification(
                    profileId = profileId, kind = kind, reference = reference.trim(),
                    status = VerificationStatus.PENDING_REVIEW
                )
            )
        }

    fun reviewVerification(verificationId: String, approve: Boolean, note: String = "") =
        mutate { s ->
            val v = s.verifications.firstOrNull { it.id == verificationId } ?: return@mutate s
            var next = s.copy(verifications = s.verifications.map {
                if (it.id == verificationId) it.copy(
                    status = if (approve) VerificationStatus.VERIFIED else VerificationStatus.REJECTED,
                    reviewerNote = note, updatedAt = nowMs()
                ) else it
            })
            next = notify(
                next, v.profileId,
                if (approve) "Verification approved" else "Verification rejected",
                "${v.kind.name.replace('_', ' ')} was ${if (approve) "verified" else "rejected"} by manual review."
            )
            next
        }

    // ---- Parcels & trips --------------------------------------------------

    fun saveParcel(parcel: Parcel) = mutate { s ->
        val exists = s.parcels.any { it.id == parcel.id }
        s.copy(parcels = if (exists) s.parcels.map { if (it.id == parcel.id) parcel else it }
        else listOf(parcel) + s.parcels)
    }

    fun cancelParcel(parcelId: String) = mutate { s ->
        s.copy(
            parcels = s.parcels.map {
                if (it.id == parcelId) it.copy(status = ParcelStatus.CANCELLED) else it
            },
            bookings = s.bookings.map {
                if (it.parcelId == parcelId && it.status == BookingStatus.REQUESTED)
                    it.copy(status = BookingStatus.CANCELLED, updatedAt = nowMs()) else it
            }
        )
    }

    fun saveTrip(trip: Trip) = mutate { s ->
        val exists = s.trips.any { it.id == trip.id }
        s.copy(trips = if (exists) s.trips.map { if (it.id == trip.id) trip else it }
        else listOf(trip) + s.trips)
    }

    fun cancelTrip(tripId: String) = mutate { s ->
        s.copy(
            trips = s.trips.map {
                if (it.id == tripId) it.copy(status = TripStatus.CANCELLED) else it
            },
            bookings = s.bookings.map {
                if (it.tripId == tripId && it.status == BookingStatus.REQUESTED)
                    it.copy(status = BookingStatus.CANCELLED, updatedAt = nowMs()) else it
            }
        )
    }

    // ---- Bookings ---------------------------------------------------------

    /** Sender requests a carrier trip for a parcel. Returns booking id via callback state. */
    fun requestBooking(parcel: Parcel, trip: Trip) = mutate { s ->
        if (s.bookings.any {
                it.parcelId == parcel.id && it.tripId == trip.id &&
                    BookingRules.isActive(it.status)
            }) return@mutate s
        val booking = Booking(
            parcelId = parcel.id, tripId = trip.id,
            senderId = parcel.senderId, carrierId = trip.carrierId,
            priceInr = parcel.priceInr,
            carrierEarningInr = Pricing.carrierEarningInr(parcel.priceInr),
            platformFeeInr = Pricing.platformFeeInr(parcel.priceInr),
            pickupOtp = BookingRules.generateOtp(),
            deliveryOtp = BookingRules.generateOtp(),
            isTestData = parcel.isTestData || trip.isTestData
        )
        var next = s.copy(bookings = listOf(booking) + s.bookings)
        next = notify(
            next, trip.carrierId, "New parcel request",
            "${parcel.category} (${parcel.weightKg} kg) ${parcel.fromStation} → ${parcel.toStation} for ₹${parcel.priceInr}.",
            booking.id
        )
        next
    }

    private fun updateBooking(
        bookingId: String,
        transform: (AppState, Booking) -> AppState
    ) = mutate { s ->
        val b = s.booking(bookingId) ?: return@mutate s
        transform(s, b.copy(updatedAt = nowMs()))
    }

    private fun replaceBooking(s: AppState, b: Booking): AppState =
        s.copy(bookings = s.bookings.map { if (it.id == b.id) b else it })

    fun acceptBooking(bookingId: String) = updateBooking(bookingId) { s, b ->
        if (!BookingRules.canTransition(b.status, BookingStatus.ACCEPTED)) return@updateBooking s
        var next = replaceBooking(s, b.copy(status = BookingStatus.ACCEPTED))
        next = next.copy(
            parcels = next.parcels.map {
                if (it.id == b.parcelId) it.copy(status = ParcelStatus.MATCHED) else it
            },
            // Other pending requests for the same parcel expire.
            bookings = next.bookings.map {
                if (it.parcelId == b.parcelId && it.id != b.id &&
                    it.status == BookingStatus.REQUESTED
                ) it.copy(status = BookingStatus.EXPIRED, updatedAt = nowMs()) else it
            }
        )
        notify(next, b.senderId, "Request accepted",
            "A verified student carrier accepted your parcel. Arrange station pickup in chat.", b.id)
    }

    fun rejectBooking(bookingId: String, reason: String) = updateBooking(bookingId) { s, b ->
        if (!BookingRules.canTransition(b.status, BookingStatus.REJECTED)) return@updateBooking s
        val next = replaceBooking(s, b.copy(status = BookingStatus.REJECTED, rejectReason = reason))
        notify(next, b.senderId, "Request rejected",
            reason.ifBlank { "The carrier could not take this parcel." }, b.id)
    }

    fun cancelBooking(bookingId: String, byProfileId: String) = updateBooking(bookingId) { s, b ->
        if (!BookingRules.canTransition(b.status, BookingStatus.CANCELLED)) return@updateBooking s
        var next = replaceBooking(
            s, b.copy(
                status = BookingStatus.CANCELLED,
                paymentStatus = if (b.paymentStatus == PaymentStatus.COLLECTED_HELD)
                    PaymentStatus.REFUNDED else b.paymentStatus
            )
        )
        next = next.copy(parcels = next.parcels.map {
            if (it.id == b.parcelId && it.status == ParcelStatus.MATCHED)
                it.copy(status = ParcelStatus.OPEN) else it
        })
        val other = if (byProfileId == b.senderId) b.carrierId else b.senderId
        notify(next, other, "Booking cancelled", "Booking ${b.id.take(8)} was cancelled.", b.id)
    }

    /** Manual payment collection (UPI/cash to platform) until Razorpay is connected. */
    fun markPaymentCollected(bookingId: String) = updateBooking(bookingId) { s, b ->
        replaceBooking(s, b.copy(paymentStatus = PaymentStatus.COLLECTED_HELD))
    }

    fun schedulePickup(bookingId: String, meetPoint: String) = updateBooking(bookingId) { s, b ->
        if (!BookingRules.canTransition(b.status, BookingStatus.PICKUP_SCHEDULED))
            return@updateBooking s
        var next = replaceBooking(
            s, b.copy(status = BookingStatus.PICKUP_SCHEDULED, meetPoint = meetPoint)
        )
        next = notify(next, b.senderId, "Pickup scheduled",
            "Meet point: ${meetPoint.ifBlank { "station entrance" }}. Keep your pickup OTP ready.", b.id)
        notify(next, b.carrierId, "Pickup scheduled",
            "Meet point: ${meetPoint.ifBlank { "station entrance" }}. Inspect the parcel openly before sealing.", b.id)
    }

    fun completeInspection(bookingId: String) = updateBooking(bookingId) { s, b ->
        if (!BookingRules.canTransition(b.status, BookingStatus.INSPECTED_SEALED))
            return@updateBooking s
        replaceBooking(
            s, b.copy(
                status = BookingStatus.INSPECTED_SEALED,
                inspectionDone = true,
                sealCode = b.sealCode.ifBlank { BookingRules.generateSealCode() }
            )
        )
    }

    fun confirmPickup(bookingId: String, enteredOtp: String): Boolean {
        val b = _state.value.booking(bookingId) ?: return false
        if (!BookingRules.canConfirmPickup(b, enteredOtp)) return false
        updateBooking(bookingId) { s, cur ->
            val next = replaceBooking(s, cur.copy(status = BookingStatus.PICKED_UP))
            notify(next, cur.senderId, "Parcel picked up",
                "Seal ${cur.sealCode} confirmed. Your parcel is with the carrier.", cur.id)
        }
        return true
    }

    fun markInTransit(bookingId: String) = updateBooking(bookingId) { s, b ->
        if (!BookingRules.canTransition(b.status, BookingStatus.IN_TRANSIT)) return@updateBooking s
        val next = replaceBooking(s, b.copy(status = BookingStatus.IN_TRANSIT))
        notify(next, b.senderId, "In transit", "Your parcel is on the train.", b.id)
    }

    fun markArrived(bookingId: String) = updateBooking(bookingId) { s, b ->
        if (!BookingRules.canTransition(b.status, BookingStatus.ARRIVED)) return@updateBooking s
        val next = replaceBooking(s, b.copy(status = BookingStatus.ARRIVED))
        notify(next, b.senderId, "Carrier arrived",
            "Ask the receiver to check the seal and share the delivery OTP.", b.id)
    }

    fun confirmDelivery(bookingId: String, enteredOtp: String): Boolean {
        val b = _state.value.booking(bookingId) ?: return false
        if (!BookingRules.canConfirmDelivery(b, enteredOtp)) return false
        updateBooking(bookingId) { s, cur ->
            var next = replaceBooking(
                s, cur.copy(
                    status = BookingStatus.DELIVERED,
                    paymentStatus = PaymentStatus.RELEASED
                )
            )
            next = next.copy(
                parcels = next.parcels.map {
                    if (it.id == cur.parcelId) it.copy(status = ParcelStatus.COMPLETED) else it
                },
                payouts = listOf(
                    Payout(bookingId = cur.id, carrierId = cur.carrierId,
                        amountInr = cur.carrierEarningInr)
                ) + next.payouts
            )
            next = notify(next, cur.carrierId, "Delivery complete",
                "₹${cur.carrierEarningInr} added to your payout ledger.", cur.id)
            notify(next, cur.senderId, "Delivered", "Your parcel was delivered. Please rate the carrier.", cur.id)
        }
        return true
    }

    // ---- Chat, reviews, disputes, payouts --------------------------------

    fun sendMessage(bookingId: String, fromProfileId: String, text: String) {
        if (text.isBlank()) return
        mutate { s ->
            val b = s.booking(bookingId) ?: return@mutate s
            var next = s.copy(
                messages = s.messages + Message(
                    bookingId = bookingId, senderProfileId = fromProfileId, text = text.trim()
                )
            )
            val other = if (fromProfileId == b.senderId) b.carrierId else b.senderId
            next = notify(next, other, "New message", text.trim().take(80), bookingId)
            next
        }
    }

    fun submitReview(bookingId: String, fromProfileId: String, stars: Int, comment: String) =
        updateBooking(bookingId) { s, b ->
            val to = if (fromProfileId == b.senderId) b.carrierId else b.senderId
            var next = s.copy(
                reviews = s.reviews.filterNot {
                    it.bookingId == bookingId && it.fromProfileId == fromProfileId
                } + Review(
                    bookingId = bookingId, fromProfileId = fromProfileId,
                    toProfileId = to, stars = stars.coerceIn(1, 5), comment = comment.trim()
                )
            )
            val bothRated = next.reviews.count { it.bookingId == bookingId } >= 2
            if (b.status == BookingStatus.DELIVERED && bothRated) {
                next = replaceBooking(next, b.copy(status = BookingStatus.RATED))
            }
            notify(next, to, "You received a rating", "$stars star rating on booking ${b.id.take(8)}.", b.id)
        }

    fun raiseDispute(bookingId: String, byProfileId: String, reason: String) =
        updateBooking(bookingId) { s, b ->
            var next = s.copy(
                disputes = listOf(
                    Dispute(bookingId = bookingId, raisedByProfileId = byProfileId, reason = reason)
                ) + s.disputes
            )
            if (BookingRules.canTransition(b.status, BookingStatus.DISPUTED)) {
                next = replaceBooking(next, b.copy(status = BookingStatus.DISPUTED))
            }
            val other = if (byProfileId == b.senderId) b.carrierId else b.senderId
            notify(next, other, "Dispute raised", reason.take(100), bookingId)
        }

    /** Admin resolution: refund sender, release to carrier, or reject the dispute. */
    fun resolveDispute(disputeId: String, outcome: DisputeStatus, note: String) = mutate { s ->
        val d = s.disputes.firstOrNull { it.id == disputeId } ?: return@mutate s
        val b = s.booking(d.bookingId)
        var next = s.copy(disputes = s.disputes.map {
            if (it.id == disputeId) it.copy(status = outcome, resolutionNote = note) else it
        })
        if (b != null) {
            next = when (outcome) {
                DisputeStatus.RESOLVED_REFUND -> replaceBooking(
                    next, b.copy(status = BookingStatus.CANCELLED,
                        paymentStatus = PaymentStatus.REFUNDED)
                )
                DisputeStatus.RESOLVED_RELEASE -> {
                    var n = replaceBooking(
                        next, b.copy(status = BookingStatus.DELIVERED,
                            paymentStatus = PaymentStatus.RELEASED)
                    )
                    if (n.payouts.none { it.bookingId == b.id }) {
                        n = n.copy(payouts = listOf(
                            Payout(bookingId = b.id, carrierId = b.carrierId,
                                amountInr = b.carrierEarningInr)
                        ) + n.payouts)
                    }
                    n
                }
                else -> replaceBooking(
                    next, b.copy(
                        status = if (b.paymentStatus == PaymentStatus.RELEASED)
                            BookingStatus.DELIVERED else BookingStatus.ACCEPTED
                    )
                )
            }
            next = notify(next, b.senderId, "Dispute resolved", note.ifBlank { outcome.name }, b.id)
            next = notify(next, b.carrierId, "Dispute resolved", note.ifBlank { outcome.name }, b.id)
        }
        next
    }

    fun markPayoutPaid(payoutId: String) = mutate { s ->
        val p = s.payouts.firstOrNull { it.id == payoutId } ?: return@mutate s
        var next = s.copy(payouts = s.payouts.map {
            if (it.id == payoutId) it.copy(status = PayoutStatus.PAID, paidAt = nowMs()) else it
        })
        next = notify(next, p.carrierId, "Payout sent", "₹${p.amountInr} payout marked paid (manual transfer).")
        next
    }

    fun markNotificationsRead(profileId: String) = mutate { s ->
        s.copy(notifications = s.notifications.map {
            if (it.profileId == profileId) it.copy(read = true) else it
        })
    }

    // ---- Test data (Admin only, clearly labelled) --------------------------

    fun loadTestData() = mutate { s ->
        if (s.profiles.any { it.isTestData }) return@mutate s
        val sender = Profile(
            name = "TEST DATA Sender", phone = "9000000001", college = "Test College",
            city = "Lucknow", role = Role.SENDER, isTestData = true
        )
        val carrier = Profile(
            name = "TEST DATA Carrier", phone = "9000000002", college = "Test College",
            city = "Ghaziabad", role = Role.CARRIER, isTestData = true
        )
        val today = java.time.LocalDate.now().plusDays(1).toString()
        val parcel = Parcel(
            senderId = sender.id, category = "Documents",
            description = "TEST DATA parcel", weightKg = 0.8,
            declaredValueInr = 500, fromStation = Stations.all[0], toStation = Stations.all[5],
            date = today, receiverName = "Test Receiver", receiverPhone = "9000000003",
            contentsDeclared = true, prohibitedAcknowledged = true,
            priceInr = Pricing.priceInr(0.8) ?: 149, isTestData = true
        )
        val trip = Trip(
            carrierId = carrier.id, trainNumber = "12004", trainName = "Test Express",
            fromStation = Stations.all[0], toStation = Stations.all[5], date = today,
            departureTime = "07:00", arrivalTime = "13:30", capacityKg = 4.0,
            isTestData = true
        )
        s.copy(
            profiles = s.profiles + sender + carrier,
            verifications = s.verifications + listOf(
                Verification(profileId = carrier.id, kind = VerificationKind.COLLEGE_ID,
                    reference = "TEST", status = VerificationStatus.VERIFIED),
                Verification(profileId = carrier.id, kind = VerificationKind.GOVERNMENT_ID,
                    reference = "TEST", status = VerificationStatus.VERIFIED)
            ),
            parcels = listOf(parcel) + s.parcels,
            trips = listOf(trip) + s.trips
        )
    }

    fun clearTestData() = mutate { s ->
        val testProfileIds = s.profiles.filter { it.isTestData }.map { it.id }.toSet()
        val testBookingIds = s.bookings.filter { it.isTestData }.map { it.id }.toSet()
        s.copy(
            profiles = s.profiles.filterNot { it.isTestData },
            activeProfileId = if (s.activeProfileId in testProfileIds) "" else s.activeProfileId,
            verifications = s.verifications.filterNot { it.profileId in testProfileIds },
            parcels = s.parcels.filterNot { it.isTestData },
            trips = s.trips.filterNot { it.isTestData },
            bookings = s.bookings.filterNot { it.isTestData },
            messages = s.messages.filterNot { it.bookingId in testBookingIds },
            notifications = s.notifications.filterNot { it.profileId in testProfileIds },
            reviews = s.reviews.filterNot { it.bookingId in testBookingIds },
            disputes = s.disputes.filterNot { it.bookingId in testBookingIds },
            payouts = s.payouts.filterNot { it.bookingId in testBookingIds }
        )
    }
}
