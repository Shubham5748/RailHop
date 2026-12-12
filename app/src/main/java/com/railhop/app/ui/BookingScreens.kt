package com.railhop.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.railhop.app.domain.*
import com.railhop.app.viewmodel.AppViewModel

private val timelineSteps = listOf(
    BookingStatus.REQUESTED, BookingStatus.ACCEPTED, BookingStatus.PICKUP_SCHEDULED,
    BookingStatus.INSPECTED_SEALED, BookingStatus.PICKED_UP, BookingStatus.IN_TRANSIT,
    BookingStatus.ARRIVED, BookingStatus.DELIVERED, BookingStatus.RATED
)

@Composable
fun BookingDetailScreen(vm: AppViewModel, state: AppState, bookingId: String) {
    val me = state.activeProfile
    val booking = state.booking(bookingId)
    if (booking == null || me == null) {
        EmptyState("Booking not found", "This booking may have been removed."); return
    }
    val parcel = state.parcel(booking.parcelId)
    val trip = state.trip(booking.tripId)
    val sender = state.profile(booking.senderId)
    val carrier = state.profile(booking.carrierId)
    val isSender = me.id == booking.senderId
    val isCarrier = me.id == booking.carrierId
    val messages = state.messages.filter { it.bookingId == booking.id }
        .sortedBy { it.createdAt }

    var meetPoint by remember { mutableStateOf(booking.meetPoint) }
    var otpInput by remember { mutableStateOf("") }
    var otpError by remember { mutableStateOf("") }
    var rejectReason by remember { mutableStateOf("") }
    var chatText by remember { mutableStateOf("") }
    var disputeReason by remember { mutableStateOf("") }
    var showDispute by remember { mutableStateOf(false) }
    var stars by remember { mutableStateOf(5) }
    var reviewComment by remember { mutableStateOf("") }
    val myReview = state.reviews.firstOrNull {
        it.bookingId == booking.id && it.fromProfileId == me.id
    }
    var inspectionChecks by remember {
        mutableStateOf(listOf(false, false, false, false))
    }

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    parcel?.let { "${it.category} · ${it.weightKg} kg" } ?: "Booking",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)
                )
                BookingStatusChip(booking.status)
            }
            Text("Booking ${booking.id.take(8)} · ${fmtDateTime(booking.createdAt)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (booking.isTestData) StatusChip("TEST DATA", Amber)
        }

        // Timeline
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Journey", fontWeight = FontWeight.Bold)
                    val currentIdx = timelineSteps.indexOf(booking.status)
                    timelineSteps.forEachIndexed { idx, step ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                if (currentIdx >= idx && currentIdx >= 0)
                                    Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (currentIdx >= idx && currentIdx >= 0) Teal
                                else MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                BookingRules.statusLabel(step),
                                fontWeight = if (idx == currentIdx) FontWeight.Bold
                                else FontWeight.Normal,
                                color = if (currentIdx >= idx && currentIdx >= 0)
                                    MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (booking.status in setOf(
                            BookingStatus.REJECTED, BookingStatus.CANCELLED,
                            BookingStatus.EXPIRED, BookingStatus.DISPUTED
                        )
                    ) {
                        Text(
                            "Status: ${BookingRules.statusLabel(booking.status)}" +
                                if (booking.rejectReason.isNotBlank())
                                    " — ${booking.rejectReason}" else "",
                            color = bookingColor(booking.status), fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Details
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Details", fontWeight = FontWeight.Bold)
                    parcel?.let {
                        Text("${it.fromStation} → ${it.toStation} · ${it.date}")
                        if (it.description.isNotBlank()) Text("Contents: ${it.description}")
                        Text("Declared value ₹${it.declaredValueInr} · " +
                            "Receiver ${it.receiverName} (${it.receiverPhone})")
                    }
                    trip?.let {
                        Text("Train ${it.trainNumber} ${it.trainName} · " +
                            "departs ${it.departureTime.ifBlank { "—" }}" +
                            if (it.coachSeat.isNotBlank()) " · coach/seat ${it.coachSeat}" else "")
                    }
                    Text("Sender: ${sender?.name ?: "—"} · Carrier: ${carrier?.name ?: "—"}" +
                        (carrier?.college?.let { " ($it)" } ?: ""))
                    if (booking.meetPoint.isNotBlank())
                        Text("Meet point: ${booking.meetPoint}")
                    if (booking.sealCode.isNotBlank())
                        Text("Seal code: ${booking.sealCode}", fontWeight = FontWeight.Bold)
                    HorizontalDivider(Modifier.padding(vertical = 4.dp))
                    Text("Price ₹${booking.priceInr} · carrier earns ₹${booking.carrierEarningInr} " +
                        "· platform fee ₹${booking.platformFeeInr}")
                    Text(
                        "Payment: ${booking.paymentStatus.name.replace('_', ' ')} " +
                            "(manual collection until online payments are connected)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // OTPs visible to the party who must share them
        if (isSender && BookingRules.isActive(booking.status)) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = TealDark)) {
                    Column(Modifier.padding(14.dp)) {
                        Text("Your OTPs — share only in person",
                            color = androidx.compose.ui.graphics.Color.White,
                            fontWeight = FontWeight.Bold)
                        Text("Pickup OTP: ${booking.pickupOtp}",
                            color = androidx.compose.ui.graphics.Color.White)
                        Text("Delivery OTP (for receiver): ${booking.deliveryOtp}",
                            color = androidx.compose.ui.graphics.Color.White)
                    }
                }
            }
        }

        // Actions
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when {
                    booking.status == BookingStatus.REQUESTED && isCarrier -> {
                        Button(onClick = { vm.acceptBooking(booking.id) },
                            Modifier.fillMaxWidth()) { Text("Accept parcel") }
                        LabeledField("Reject reason (optional)", rejectReason,
                            { rejectReason = it })
                        OutlinedButton(
                            onClick = { vm.rejectBooking(booking.id, rejectReason) },
                            Modifier.fillMaxWidth()
                        ) { Text("Reject request") }
                    }
                    booking.status == BookingStatus.REQUESTED && isSender -> {
                        Text("Waiting for the carrier to accept…",
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    booking.status == BookingStatus.ACCEPTED -> {
                        if (booking.paymentStatus == PaymentStatus.PENDING_COLLECTION) {
                            Button(onClick = { vm.markPaymentCollected(booking.id) },
                                Modifier.fillMaxWidth()) {
                                Text("Mark payment collected (manual UPI/cash)")
                            }
                        }
                        LabeledField("Station meet point", meetPoint, { meetPoint = it },
                            placeholder = "e.g. Platform 1, near enquiry counter")
                        Button(
                            onClick = { vm.schedulePickup(booking.id, meetPoint) },
                            Modifier.fillMaxWidth()
                        ) { Text("Schedule pickup") }
                    }
                    booking.status == BookingStatus.PICKUP_SCHEDULED && isCarrier -> {
                        Text("Open-box inspection checklist", fontWeight = FontWeight.Bold)
                        val checks = listOf(
                            "Contents match the declaration",
                            "No prohibited items",
                            "Weight looks correct",
                            "Parcel sealed in front of sender"
                        )
                        checks.forEachIndexed { idx, label ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(inspectionChecks[idx], { checked ->
                                    inspectionChecks = inspectionChecks.toMutableList()
                                        .also { it[idx] = checked }
                                })
                                Text(label)
                            }
                        }
                        Button(
                            onClick = { vm.completeInspection(booking.id) },
                            enabled = inspectionChecks.all { it },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Inspection done — generate seal code") }
                        OutlinedButton(
                            onClick = {
                                vm.rejectBooking(booking.id,
                                    "Rejected after inspection at station")
                            },
                            Modifier.fillMaxWidth()
                        ) { Text("Reject after inspection") }
                    }
                    booking.status == BookingStatus.PICKUP_SCHEDULED && isSender -> {
                        Text("Meet the carrier at ${booking.meetPoint.ifBlank { "the station" }}. " +
                            "Open the parcel for inspection, then share your pickup OTP.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    booking.status == BookingStatus.INSPECTED_SEALED && isCarrier -> {
                        Text("Seal code ${booking.sealCode}. Enter the sender's pickup OTP:",
                            fontWeight = FontWeight.SemiBold)
                        LabeledField("Pickup OTP", otpInput, { otpInput = it })
                        if (otpError.isNotEmpty())
                            Text(otpError, color = MaterialTheme.colorScheme.error)
                        Button(
                            onClick = {
                                otpError = if (vm.confirmPickup(booking.id, otpInput)) ""
                                else "Wrong OTP. Ask the sender to check and retry."
                            },
                            Modifier.fillMaxWidth()
                        ) { Text("Confirm pickup") }
                    }
                    booking.status == BookingStatus.PICKED_UP && isCarrier -> {
                        Button(onClick = { vm.markInTransit(booking.id) },
                            Modifier.fillMaxWidth()) { Text("Train departed — in transit") }
                    }
                    booking.status == BookingStatus.IN_TRANSIT && isCarrier -> {
                        Button(onClick = { vm.markArrived(booking.id) },
                            Modifier.fillMaxWidth()) { Text("I have arrived") }
                    }
                    booking.status == BookingStatus.ARRIVED && isCarrier -> {
                        Text("Check the seal with the receiver, then enter the delivery OTP:",
                            fontWeight = FontWeight.SemiBold)
                        LabeledField("Delivery OTP", otpInput, { otpInput = it })
                        if (otpError.isNotEmpty())
                            Text(otpError, color = MaterialTheme.colorScheme.error)
                        Button(
                            onClick = {
                                otpError = if (vm.confirmDelivery(booking.id, otpInput)) ""
                                else "Wrong OTP. Ask the receiver to check and retry."
                            },
                            Modifier.fillMaxWidth()
                        ) { Text("Confirm delivery & release payment") }
                    }
                }

                if (BookingRules.canTransition(booking.status, BookingStatus.CANCELLED) &&
                    booking.status != BookingStatus.REQUESTED
                ) {
                    OutlinedButton(
                        onClick = { vm.cancelBooking(booking.id, me.id) },
                        Modifier.fillMaxWidth()
                    ) { Text("Cancel booking") }
                }
                if (booking.status == BookingStatus.REQUESTED && isSender) {
                    OutlinedButton(
                        onClick = { vm.cancelBooking(booking.id, me.id) },
                        Modifier.fillMaxWidth()
                    ) { Text("Withdraw request") }
                }
            }
        }

        // Rating
        if (booking.status == BookingStatus.DELIVERED ||
            booking.status == BookingStatus.RATED
        ) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            if (isSender) "Rate the carrier" else "Rate the sender",
                            fontWeight = FontWeight.Bold
                        )
                        if (myReview != null) {
                            Text("You rated ${myReview.stars} ★" +
                                if (myReview.comment.isNotBlank())
                                    " — ${myReview.comment}" else "")
                        } else {
                            Row {
                                (1..5).forEach { s ->
                                    IconButton(onClick = { stars = s }) {
                                        Icon(
                                            if (s <= stars) Icons.Filled.Star
                                            else Icons.Filled.StarBorder,
                                            contentDescription = "$s stars",
                                            tint = Amber
                                        )
                                    }
                                }
                            }
                            LabeledField("Comment (optional)", reviewComment,
                                { reviewComment = it })
                            Button(
                                onClick = {
                                    vm.submitReview(booking.id, me.id, stars, reviewComment)
                                },
                                Modifier.fillMaxWidth()
                            ) { Text("Submit rating") }
                        }
                    }
                }
            }
        }

        // Dispute
        item {
            val openDispute = state.disputes.firstOrNull {
                it.bookingId == booking.id && it.status == DisputeStatus.OPEN
            }
            if (openDispute != null) {
                Card(colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Column(Modifier.padding(14.dp)) {
                        Text("Dispute open", fontWeight = FontWeight.Bold)
                        Text(openDispute.reason)
                        Text("Admin will review and resolve from the Admin section.",
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
            } else if (BookingRules.isActive(booking.status) ||
                booking.status == BookingStatus.DELIVERED
            ) {
                if (!showDispute) {
                    TextButton(onClick = { showDispute = true }) {
                        Text("Report a problem / raise dispute")
                    }
                } else {
                    LabeledField("What went wrong?", disputeReason, { disputeReason = it },
                        singleLine = false)
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            if (disputeReason.isNotBlank()) {
                                vm.raiseDispute(booking.id, me.id, disputeReason)
                                showDispute = false
                            }
                        },
                        Modifier.fillMaxWidth()
                    ) { Text("Raise dispute") }
                }
            }
        }

        // Chat
        item { SectionTitle("Chat") }
        if (messages.isEmpty()) item {
            Text("Coordinate the station meet point here. Phone numbers stay private.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(messages) { msg ->
            val mine = msg.senderProfileId == me.id
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start
            ) {
                Box(
                    Modifier
                        .background(
                            if (mine) Teal else MaterialTheme.colorScheme.surfaceVariant,
                            RoundedCornerShape(14.dp)
                        )
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .widthIn(max = 280.dp)
                ) {
                    Column {
                        Text(msg.text,
                            color = if (mine) androidx.compose.ui.graphics.Color.White
                            else MaterialTheme.colorScheme.onSurface)
                        Text(fmtDateTime(msg.createdAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (mine) androidx.compose.ui.graphics.Color.White
                            else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("I have reached the station", "Train is delayed",
                    "Please share platform").forEach { quick ->
                    AssistChip(onClick = { vm.sendMessage(booking.id, me.id, quick) },
                        label = { Text(quick, style = MaterialTheme.typography.labelSmall) })
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = chatText, onValueChange = { chatText = it },
                    placeholder = { Text("Message…") },
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = {
                    vm.sendMessage(booking.id, me.id, chatText); chatText = ""
                }) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send",
                        tint = Teal)
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}
