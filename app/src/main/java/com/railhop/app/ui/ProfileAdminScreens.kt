package com.railhop.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.railhop.app.domain.*
import com.railhop.app.viewmodel.AppViewModel

@Composable
fun ProfileScreen(vm: AppViewModel, state: AppState, nav: (Screen) -> Unit) {
    val me = state.activeProfile ?: return
    val myPayouts = state.payouts.filter { it.carrierId == me.id }
    val pendingPayout = myPayouts.filter { it.status == PayoutStatus.PENDING }
        .sumOf { it.amountInr }
    val paidOut = myPayouts.filter { it.status == PayoutStatus.PAID }.sumOf { it.amountInr }

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Spacer(Modifier.height(8.dp))
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Person, null, tint = Teal,
                            modifier = Modifier.size(36.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(me.name, style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold)
                            Text("${me.college} · ${me.city}",
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (me.isTestData) StatusChip("TEST DATA", Amber)
                    }
                    Text("Phone ${me.phone} · Role ${me.role.name.lowercase()}")
                    RatingText(state.ratingOf(me.id), state.completedDeliveries(me.id))
                    if (state.isVerifiedCarrier(me.id)) StatusChip("Verified student carrier")
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("Pending payout", "₹$pendingPayout", Modifier.weight(1f))
                StatCard("Paid out", "₹$paidOut", Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Button(onClick = { nav(Screen.ProfileEdit) }, Modifier.fillMaxWidth()) {
                Text("Edit profile")
            }
            OutlinedButton(onClick = { nav(Screen.Verification) }, Modifier.fillMaxWidth()) {
                Text("Verification centre")
            }
            OutlinedButton(onClick = { nav(Screen.Activity) }, Modifier.fillMaxWidth()) {
                Text("Activity & notifications")
            }
            SectionTitle("Switch profile")
            Text(
                "RailHop on this device can hold sender and carrier profiles. " +
                    "With the hosted backend, each person signs in on their own phone.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        items(state.profiles) { profile ->
            Card(
                Modifier.fillMaxWidth().clickable { vm.switchProfile(profile.id) },
                colors = CardDefaults.cardColors(
                    containerColor = if (profile.id == me.id)
                        MaterialTheme.colorScheme.surfaceVariant
                    else MaterialTheme.colorScheme.surface
                )
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(profile.name, fontWeight = FontWeight.SemiBold)
                        Text("${profile.college} · ${profile.role.name.lowercase()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (profile.isTestData) StatusChip("TEST DATA", Amber)
                    if (profile.id == me.id) StatusChip("Active")
                }
            }
        }
        item {
            OutlinedButton(onClick = { nav(Screen.ProfileEdit) }, Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Add, null); Spacer(Modifier.width(6.dp))
                Text("Add another profile")
            }
            SectionTitle("Earnings & payout ledger")
        }
        if (myPayouts.isEmpty()) item {
            EmptyState("No earnings yet",
                "Complete a delivery and your 80% earning will appear here.")
        }
        items(myPayouts.sortedByDescending { it.createdAt }) { payout ->
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("₹${payout.amountInr}", fontWeight = FontWeight.Bold)
                        Text("Booking ${payout.bookingId.take(8)} · ${fmtDateTime(payout.createdAt)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    StatusChip(payout.status.name,
                        if (payout.status == PayoutStatus.PAID)
                            androidx.compose.ui.graphics.Color(0xFF15803D) else Amber)
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
fun ProfileEditScreen(vm: AppViewModel, state: AppState, back: () -> Unit) {
    val existing = state.activeProfile
    var isNew by remember { mutableStateOf(existing == null) }
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var phone by remember { mutableStateOf(existing?.phone ?: "") }
    var college by remember { mutableStateOf(existing?.college ?: "") }
    var city by remember { mutableStateOf(existing?.city ?: "") }
    var role by remember { mutableStateOf(existing?.role ?: Role.BOTH) }
    var error by remember { mutableStateOf("") }

    LazyColumn(
        Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            if (existing != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(isNew, { isNew = it })
                    Spacer(Modifier.width(8.dp))
                    Text("Create a new profile instead of editing")
                }
            }
            LabeledField("Full name", name, { name = it })
        }
        item {
            LabeledField("Phone number", phone, { phone = it },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
        }
        item { LabeledField("College", college, { college = it },
            placeholder = "e.g. ABES Institute of Technology") }
        item { LabeledField("City", city, { city = it }, placeholder = "Lucknow / Ghaziabad") }
        item {
            Text("I want to", fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Role.entries.forEach { r ->
                    FilterChip(
                        selected = role == r, onClick = { role = r },
                        label = { Text(r.name.lowercase().replaceFirstChar { it.uppercase() }) }
                    )
                }
            }
            if (error.isNotEmpty()) {
                Text(error, color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 8.dp))
            }
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    error = when {
                        name.isBlank() -> "Enter your name."
                        phone.length < 10 -> "Enter a valid phone number."
                        college.isBlank() -> "Enter your college."
                        else -> ""
                    }
                    if (error.isEmpty()) {
                        val profile = if (isNew || existing == null) Profile(
                            name = name.trim(), phone = phone.trim(),
                            college = college.trim(), city = city.trim(), role = role
                        ) else existing.copy(
                            name = name.trim(), phone = phone.trim(),
                            college = college.trim(), city = city.trim(), role = role
                        )
                        vm.saveProfile(profile)
                        back()
                    }
                },
                Modifier.fillMaxWidth()
            ) { Text("Save profile") }
        }
    }
}

@Composable
fun VerificationScreen(vm: AppViewModel, state: AppState) {
    val me = state.activeProfile ?: return
    val kinds = listOf(
        VerificationKind.PHONE to "Phone number",
        VerificationKind.COLLEGE_ID to "College ID",
        VerificationKind.GOVERNMENT_ID to "Government ID",
        VerificationKind.TRAIN_TICKET to "Confirmed train ticket / PNR"
    )
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Spacer(Modifier.height(8.dp))
            Text(
                "Verification is reviewed manually by the RailHop admin until a KYC " +
                    "provider is connected. Submit a reference only — never enter your " +
                    "full Aadhaar or ID number in the app.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        items(kinds) { (kind, label) ->
            val status = state.verificationStatus(me.id, kind)
            var reference by remember(kind) { mutableStateOf("") }
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(label, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        StatusChip(
                            status.name.replace('_', ' '),
                            when (status) {
                                VerificationStatus.VERIFIED ->
                                    androidx.compose.ui.graphics.Color(0xFF15803D)
                                VerificationStatus.REJECTED ->
                                    androidx.compose.ui.graphics.Color(0xFFB91C1C)
                                VerificationStatus.PENDING_REVIEW -> Amber
                                else -> MaterialTheme.colorScheme.outline
                            }
                        )
                    }
                    if (status != VerificationStatus.VERIFIED) {
                        LabeledField("Reference / note for reviewer", reference,
                            { reference = it },
                            placeholder = "e.g. College ID shown to admin on WhatsApp")
                        Button(
                            onClick = { vm.submitVerification(me.id, kind, reference) },
                            enabled = status != VerificationStatus.PENDING_REVIEW,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (status == VerificationStatus.PENDING_REVIEW)
                                "Pending manual review" else "Submit for review")
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
fun ActivityScreen(vm: AppViewModel, state: AppState, nav: (Screen) -> Unit) {
    val me = state.activeProfile ?: return
    val mine = state.notifications.filter { it.profileId == me.id }
        .sortedByDescending { it.createdAt }
    LaunchedEffect(me.id) { vm.markNotificationsRead(me.id) }
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item { Spacer(Modifier.height(8.dp)) }
        if (mine.isEmpty()) item {
            EmptyState("No activity yet",
                "Requests, acceptances, OTP events and payouts will appear here.")
        }
        items(mine) { n ->
            Card(
                Modifier.fillMaxWidth().then(
                    if (n.bookingId.isNotBlank())
                        Modifier.clickable { nav(Screen.BookingDetail(n.bookingId)) }
                    else Modifier
                )
            ) {
                Column(Modifier.padding(14.dp)) {
                    Text(n.title, fontWeight = FontWeight.SemiBold)
                    Text(n.body, style = MaterialTheme.typography.bodyMedium)
                    Text(fmtDateTime(n.createdAt), style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
fun AdminScreen(vm: AppViewModel, state: AppState, nav: (Screen) -> Unit) {
    val pendingVerifications = state.verifications
        .filter { it.status == VerificationStatus.PENDING_REVIEW }
        .sortedByDescending { it.updatedAt }
    val openDisputes = state.disputes.filter { it.status == DisputeStatus.OPEN }
    val pendingPayouts = state.payouts.filter { it.status == PayoutStatus.PENDING }
    val activeBookings = state.bookings.filter { BookingRules.isActive(it.status) }

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Spacer(Modifier.height(8.dp))
            Text(
                "Operations for manual verification, payment collection, disputes " +
                    "and payouts. Protect this section with admin sign-in before public launch.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("Profiles", "${state.profiles.size}", Modifier.weight(1f))
                StatCard("Open parcels",
                    "${state.parcels.count { it.status == ParcelStatus.OPEN }}",
                    Modifier.weight(1f))
                StatCard("Open trips",
                    "${state.trips.count { it.status == TripStatus.OPEN }}",
                    Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("Active bookings", "${activeBookings.size}", Modifier.weight(1f))
                StatCard("Pending payouts",
                    "₹${pendingPayouts.sumOf { it.amountInr }}", Modifier.weight(1f))
                StatCard("Platform fees",
                    "₹${state.bookings.filter {
                        it.paymentStatus == PaymentStatus.RELEASED
                    }.sumOf { it.platformFeeInr }}", Modifier.weight(1f))
            }
        }

        item { SectionTitle("Verification queue (${pendingVerifications.size})") }
        if (pendingVerifications.isEmpty()) item {
            EmptyState("Queue clear", "No verification submissions waiting for review.")
        }
        items(pendingVerifications) { v ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "${state.profile(v.profileId)?.name ?: "Profile"} · " +
                            v.kind.name.replace('_', ' '),
                        fontWeight = FontWeight.Bold
                    )
                    Text("Reference: ${v.reference.ifBlank { "—" }} · ${fmtDateTime(v.updatedAt)}",
                        style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { vm.reviewVerification(v.id, true) },
                            Modifier.weight(1f)) { Text("Approve") }
                        OutlinedButton(onClick = { vm.reviewVerification(v.id, false) },
                            Modifier.weight(1f)) { Text("Reject") }
                    }
                }
            }
        }

        item { SectionTitle("Open disputes (${openDisputes.size})") }
        if (openDisputes.isEmpty()) item {
            EmptyState("No open disputes", "Disputes raised on bookings will appear here.")
        }
        items(openDisputes) { d ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Booking ${d.bookingId.take(8)} · raised by " +
                        (state.profile(d.raisedByProfileId)?.name ?: "user"),
                        fontWeight = FontWeight.Bold)
                    Text(d.reason)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                vm.resolveDispute(d.id, DisputeStatus.RESOLVED_REFUND,
                                    "Refunded to sender after admin review.")
                            }, Modifier.weight(1f)
                        ) { Text("Refund sender") }
                        OutlinedButton(
                            onClick = {
                                vm.resolveDispute(d.id, DisputeStatus.RESOLVED_RELEASE,
                                    "Released to carrier after admin review.")
                            }, Modifier.weight(1f)
                        ) { Text("Release carrier") }
                    }
                    TextButton(onClick = {
                        vm.resolveDispute(d.id, DisputeStatus.RESOLVED_REJECTED,
                            "Dispute reviewed and rejected.")
                    }) { Text("Reject dispute") }
                }
            }
        }

        item { SectionTitle("Pending payouts (${pendingPayouts.size})") }
        if (pendingPayouts.isEmpty()) item {
            EmptyState("No pending payouts", "Carrier earnings awaiting manual transfer appear here.")
        }
        items(pendingPayouts) { p ->
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("₹${p.amountInr} to ${state.profile(p.carrierId)?.name ?: "carrier"}",
                            fontWeight = FontWeight.Bold)
                        Text("Booking ${p.bookingId.take(8)} · ${fmtDateTime(p.createdAt)}",
                            style = MaterialTheme.typography.bodySmall)
                    }
                    Button(onClick = { vm.markPayoutPaid(p.id) }) { Text("Mark paid") }
                }
            }
        }

        item { SectionTitle("All bookings") }
        if (state.bookings.isEmpty()) item {
            EmptyState("No bookings yet", "Bookings will appear here once users start matching.")
        }
        items(state.bookings.sortedByDescending { it.createdAt }) { booking ->
            BookingCard(state, booking) { nav(Screen.BookingDetail(booking.id)) }
        }

        item {
            SectionTitle("Test data")
            Text(
                "Optional sample sender/carrier/parcel/trip for trying flows. " +
                    "Everything is labelled TEST DATA and can be cleared in one tap. " +
                    "The real marketplace starts empty.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { vm.loadTestData() }, Modifier.weight(1f)) {
                    Text("Load TEST DATA")
                }
                OutlinedButton(onClick = { vm.clearTestData() }, Modifier.weight(1f)) {
                    Text("Clear TEST DATA")
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}
