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
import java.time.LocalDate

@Composable
fun OnboardingScreen(vm: AppViewModel, nav: (Screen) -> Unit) {
    LazyColumn(
        Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Icon(Icons.Filled.Train, contentDescription = null,
                modifier = Modifier.size(56.dp), tint = Teal)
            Text("Welcome to RailHop", style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold)
            Text(
                "Send a parcel with a verified student already travelling by train — " +
                    "Lucknow ↔ Delhi/Ghaziabad, station to station, same day.",
                style = MaterialTheme.typography.bodyLarge
            )
            Spacer(Modifier.height(8.dp))
            Card(colors = CardDefaults.cardColors(containerColor = TealDark)) {
                Column(Modifier.padding(16.dp)) {
                    Text("Fixed student pricing", color = androidx.compose.ui.graphics.Color.White,
                        fontWeight = FontWeight.Bold)
                    Text(
                        "Up to 1 kg ₹149 · 1–3 kg ₹249 · 3–5 kg ₹349\n" +
                            "Carrier earns 80%, platform fee 20%.",
                        color = androidx.compose.ui.graphics.Color.White
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Button(onClick = { nav(Screen.ProfileEdit) }, Modifier.fillMaxWidth()) {
                Text("Create your profile")
            }
            OutlinedButton(onClick = { nav(Screen.Admin) }, Modifier.fillMaxWidth()) {
                Text("Admin / operations")
            }
            Text(
                "Verification and payment collection are manual until provider accounts " +
                    "are connected. No fake carriers or parcels — the marketplace starts empty " +
                    "and fills with real trips and parcels.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun HomeScreen(
    vm: AppViewModel, state: AppState,
    nav: (Screen) -> Unit, goTab: (Screen) -> Unit
) {
    val me = state.activeProfile ?: return
    val myBookings = state.bookings.filter { it.senderId == me.id || it.carrierId == me.id }
    val active = myBookings.filter { BookingRules.isActive(it.status) }
    val earned = state.payouts.filter { it.carrierId == me.id }.sumOf { it.amountInr }
    val openTrips = state.trips.filter { it.status == TripStatus.OPEN }
        .sortedWith(compareBy({ it.date }, { it.departureTime }))

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Spacer(Modifier.height(8.dp))
            Text("Hi, ${me.name.substringBefore(' ')} 👋",
                style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                if (state.isVerifiedCarrier(me.id)) "Verified student carrier"
                else "Complete verification to carry parcels",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = { goTab(Screen.Send) }, Modifier.weight(1f)) {
                    Icon(Icons.Filled.Inventory2, null); Spacer(Modifier.width(6.dp))
                    Text("Send parcel")
                }
                Button(
                    onClick = { goTab(Screen.Carry) }, Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Amber,
                        contentColor = androidx.compose.ui.graphics.Color.Black)
                ) {
                    Icon(Icons.Filled.Train, null); Spacer(Modifier.width(6.dp))
                    Text("Carry & earn")
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("Active bookings", "${active.size}", Modifier.weight(1f))
                StatCard("Earned (ledger)", "₹$earned", Modifier.weight(1f))
                StatCard("Open trips", "${openTrips.size}", Modifier.weight(1f))
            }
        }
        item { SectionTitle("Upcoming carrier trips") }
        if (openTrips.isEmpty()) {
            item {
                EmptyState("No trips yet",
                    "The marketplace is empty right now. Post your train trip from Carry, " +
                        "or create a parcel in Send and carriers on your route will match.")
            }
        }
        items(openTrips.take(10)) { trip -> TripCard(state, trip) }
        item { SectionTitle("Your active bookings") }
        if (active.isEmpty()) item {
            EmptyState("Nothing active", "Your parcel and carrying bookings will appear here.")
        }
        items(active) { booking -> BookingCard(state, booking) { nav(Screen.BookingDetail(booking.id)) } }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier) {
        Column(Modifier.padding(12.dp)) {
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun TripCard(state: AppState, trip: Trip, onClick: (() -> Unit)? = null) {
    val carrier = state.profile(trip.carrierId)
    Card(
        Modifier.fillMaxWidth().then(
            if (onClick != null) Modifier.clickable { onClick() } else Modifier
        )
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Train, null, tint = Teal)
                Spacer(Modifier.width(8.dp))
                Text("${trip.trainNumber} ${trip.trainName}".trim(),
                    fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                if (trip.isTestData) StatusChip("TEST DATA", Amber)
                else if (state.isVerifiedCarrier(trip.carrierId))
                    StatusChip("Verified student")
            }
            Text("${trip.fromStation} → ${trip.toStation}")
            Text(
                "${trip.date} · departs ${trip.departureTime.ifBlank { "—" }} · " +
                    "arrives ${trip.arrivalTime.ifBlank { "—" }} · space ${trip.capacityKg} kg",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "${carrier?.name ?: "Carrier"} · ${carrier?.college ?: ""}",
                style = MaterialTheme.typography.bodySmall
            )
            RatingText(state.ratingOf(trip.carrierId), state.completedDeliveries(trip.carrierId))
        }
    }
}

@Composable
fun ParcelCard(state: AppState, parcel: Parcel, onClick: (() -> Unit)? = null) {
    Card(
        Modifier.fillMaxWidth().then(
            if (onClick != null) Modifier.clickable { onClick() } else Modifier
        )
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Inventory2, null, tint = Teal)
                Spacer(Modifier.width(8.dp))
                Text("${parcel.category} · ${parcel.weightKg} kg",
                    fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("₹${parcel.priceInr}", fontWeight = FontWeight.Bold, color = Teal)
            }
            if (parcel.description.isNotBlank()) Text(parcel.description)
            Text("${parcel.fromStation} → ${parcel.toStation} · ${parcel.date}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusChip(parcel.status.name)
                if (parcel.isTestData) StatusChip("TEST DATA", Amber)
                Text("Declared value ₹${parcel.declaredValueInr}",
                    style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
fun BookingCard(state: AppState, booking: Booking, onClick: () -> Unit) {
    val parcel = state.parcel(booking.parcelId)
    val trip = state.trip(booking.tripId)
    Card(Modifier.fillMaxWidth().clickable { onClick() }) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    parcel?.let { "${it.category} · ${it.weightKg} kg" } ?: "Booking",
                    fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)
                )
                BookingStatusChip(booking.status)
            }
            Text(
                "${parcel?.fromStation ?: ""} → ${parcel?.toStation ?: ""}" +
                    (trip?.let { " · Train ${it.trainNumber} · ${it.date}" } ?: ""),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text("₹${booking.priceInr}", fontWeight = FontWeight.SemiBold)
                Text("Payment: ${booking.paymentStatus.name.replace('_', ' ')}",
                    style = MaterialTheme.typography.bodySmall)
                if (booking.isTestData) StatusChip("TEST DATA", Amber)
            }
            Text(fmtDateTime(booking.createdAt), style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ---- Send -----------------------------------------------------------------

@Composable
fun SendScreen(vm: AppViewModel, state: AppState, nav: (Screen) -> Unit) {
    val me = state.activeProfile ?: return
    val mine = state.parcels.filter { it.senderId == me.id }
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Spacer(Modifier.height(8.dp))
            Button(onClick = { nav(Screen.ParcelForm()) }, Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Add, null); Spacer(Modifier.width(6.dp))
                Text("Create a parcel")
            }
            SectionTitle("Your parcels")
        }
        if (mine.isEmpty()) item {
            EmptyState("No parcels yet",
                "Create a parcel and RailHop will match verified student carriers " +
                    "travelling your route on that date.")
        }
        items(mine) { parcel ->
            Column {
                ParcelCard(state, parcel)
                if (parcel.status == ParcelStatus.OPEN) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { nav(Screen.Matches(parcel.id)) },
                            Modifier.weight(1f)) { Text("Find carriers") }
                        OutlinedButton(onClick = { nav(Screen.ParcelForm(parcel.id)) }) {
                            Text("Edit")
                        }
                        OutlinedButton(onClick = { vm.cancelParcel(parcel.id) }) {
                            Text("Cancel")
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
fun ParcelFormScreen(
    vm: AppViewModel, state: AppState, parcelId: String?,
    back: () -> Unit, nav: (Screen) -> Unit
) {
    val me = state.activeProfile ?: return
    val existing = parcelId?.let { state.parcel(it) }
    var category by remember { mutableStateOf(existing?.category ?: Stations.categories[0]) }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var weight by remember { mutableStateOf(existing?.weightKg?.toString() ?: "") }
    var dimensions by remember { mutableStateOf(existing?.dimensions ?: "") }
    var declaredValue by remember {
        mutableStateOf(existing?.declaredValueInr?.takeIf { it > 0 }?.toString() ?: "")
    }
    var from by remember { mutableStateOf(existing?.fromStation ?: Stations.all[0]) }
    var to by remember { mutableStateOf(existing?.toStation ?: Stations.all[5]) }
    var date by remember {
        mutableStateOf(existing?.date ?: LocalDate.now().plusDays(1).toString())
    }
    var receiverName by remember { mutableStateOf(existing?.receiverName ?: "") }
    var receiverPhone by remember { mutableStateOf(existing?.receiverPhone ?: "") }
    var contentsDeclared by remember { mutableStateOf(existing?.contentsDeclared ?: false) }
    var prohibitedAck by remember { mutableStateOf(existing?.prohibitedAcknowledged ?: false) }
    var error by remember { mutableStateOf("") }

    val weightKg = weight.toDoubleOrNull()
    val price = weightKg?.let { Pricing.priceInr(it) }

    LazyColumn(
        Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { DropdownField("Category", category, Stations.categories, { category = it }) }
        item {
            LabeledField("What is inside? (be specific)", description, { description = it },
                placeholder = "e.g. 2 shirts and a phone charger", singleLine = false)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LabeledField("Weight (kg, max 5)", weight, { weight = it },
                    Modifier.weight(1f),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                LabeledField("Declared value (₹)", declaredValue, { declaredValue = it },
                    Modifier.weight(1f),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            }
        }
        item { LabeledField("Size (optional)", dimensions, { dimensions = it },
            placeholder = "e.g. 30 × 20 × 10 cm") }
        item {
            DropdownField("Pickup station", from, Stations.all, { from = it })
            Spacer(Modifier.height(10.dp))
            DropdownField("Delivery station", to, Stations.all, { to = it })
        }
        item {
            LabeledField("Travel date (yyyy-MM-dd)", date, { date = it },
                placeholder = LocalDate.now().toString())
        }
        item {
            LabeledField("Receiver name", receiverName, { receiverName = it })
            Spacer(Modifier.height(10.dp))
            LabeledField("Receiver phone", receiverPhone, { receiverPhone = it },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
        }
        item {
            Card(colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Trust & safety", fontWeight = FontWeight.Bold)
                    Text("Never send: " + Stations.prohibited.joinToString(", ") + ".",
                        style = MaterialTheme.typography.bodySmall)
                    Text(
                        "The carrier will inspect the parcel openly at the station and may " +
                            "reject it. It is then sealed with a unique seal code.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(contentsDeclared, { contentsDeclared = it })
                        Text("I declare the contents above are complete and true.")
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(prohibitedAck, { prohibitedAck = it })
                        Text("My parcel contains no prohibited items.")
                    }
                }
            }
        }
        item {
            if (price != null) {
                Card(colors = CardDefaults.cardColors(containerColor = TealDark)) {
                    Column(Modifier.padding(14.dp)) {
                        Text("Fixed price ₹$price",
                            color = androidx.compose.ui.graphics.Color.White,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Carrier earns ₹${Pricing.carrierEarningInr(price)} · " +
                                "platform fee ₹${Pricing.platformFeeInr(price)} · " +
                                "payment collected manually until online payments are connected.",
                            color = androidx.compose.ui.graphics.Color.White,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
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
                        description.isBlank() -> "Describe what is inside the parcel."
                        weightKg == null || price == null ->
                            "Weight must be between 0 and 5 kg."
                        from == to -> "Pickup and delivery stations must differ."
                        runCatching { LocalDate.parse(date) }.isFailure ->
                            "Enter the date as yyyy-MM-dd."
                        receiverName.isBlank() || receiverPhone.length < 10 ->
                            "Enter the receiver's name and a valid phone number."
                        !contentsDeclared || !prohibitedAck ->
                            "Please accept both safety declarations."
                        else -> ""
                    }
                    if (error.isEmpty()) {
                        val parcel = (existing ?: Parcel(
                            senderId = me.id, category = category, description = description,
                            weightKg = weightKg!!, fromStation = from, toStation = to,
                            date = date, receiverName = receiverName,
                            receiverPhone = receiverPhone, priceInr = price!!
                        )).copy(
                            category = category, description = description.trim(),
                            weightKg = weightKg!!, dimensions = dimensions.trim(),
                            declaredValueInr = declaredValue.toIntOrNull() ?: 0,
                            fromStation = from, toStation = to, date = date,
                            receiverName = receiverName.trim(),
                            receiverPhone = receiverPhone.trim(),
                            contentsDeclared = true, prohibitedAcknowledged = true,
                            priceInr = price!!
                        )
                        vm.saveParcel(parcel)
                        back()
                        nav(Screen.Matches(parcel.id))
                    }
                },
                Modifier.fillMaxWidth()
            ) { Text(if (existing == null) "Create parcel & find carriers" else "Save parcel") }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
fun MatchesScreen(vm: AppViewModel, state: AppState, parcelId: String, nav: (Screen) -> Unit) {
    val parcel = state.parcel(parcelId)
    if (parcel == null) {
        EmptyState("Parcel not found", "This parcel may have been removed."); return
    }
    var verifiedOnly by remember { mutableStateOf(false) }
    var minRating by remember { mutableStateOf(0f) }
    var sortByRating by remember { mutableStateOf(false) }

    var matches = Matching.matchingTrips(parcel, state.trips)
    if (verifiedOnly) matches = matches.filter { state.isVerifiedCarrier(it.carrierId) }
    matches = matches.filter { state.ratingOf(it.carrierId) >= minRating }
    if (sortByRating) matches = matches.sortedByDescending { state.ratingOf(it.carrierId) }

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Spacer(Modifier.height(8.dp))
            ParcelCard(state, parcel)
            SectionTitle("Filters")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(verifiedOnly, { verifiedOnly = it })
                Spacer(Modifier.width(8.dp)); Text("Verified carriers only")
                Spacer(Modifier.width(16.dp))
                Switch(sortByRating, { sortByRating = it })
                Spacer(Modifier.width(8.dp)); Text("Sort by rating")
            }
            Text("Minimum rating: ${"%.1f".format(minRating)}")
            Slider(minRating, { minRating = it }, valueRange = 0f..5f, steps = 9)
            SectionTitle("Matching carriers (${matches.size})")
        }
        if (matches.isEmpty()) item {
            EmptyState("No carrier matched yet",
                "No open trip fits this route, date and weight right now. " +
                    "Your parcel stays open — check back, or adjust the date.")
        }
        items(matches) { trip ->
            val alreadyRequested = state.bookings.any {
                it.parcelId == parcel.id && it.tripId == trip.id &&
                    BookingRules.isActive(it.status)
            }
            Column {
                TripCard(state, trip)
                Button(
                    onClick = {
                        vm.requestBooking(parcel, trip)
                        nav(Screen.Bookings)
                    },
                    enabled = !alreadyRequested,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (alreadyRequested) "Request already sent"
                    else "Request this carrier · ₹${parcel.priceInr}")
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

// ---- Carry ------------------------------------------------------------------

@Composable
fun CarryScreen(vm: AppViewModel, state: AppState, nav: (Screen) -> Unit) {
    val me = state.activeProfile ?: return
    val mine = state.trips.filter { it.carrierId == me.id }
    val pendingRequests = state.bookings.count {
        it.carrierId == me.id && it.status == BookingStatus.REQUESTED
    }
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Spacer(Modifier.height(8.dp))
            if (!state.isVerifiedCarrier(me.id)) {
                Card(colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Column(Modifier.padding(14.dp)) {
                        Text("Get verified to build trust", fontWeight = FontWeight.Bold)
                        Text("Submit your college ID and government ID for manual review. " +
                            "Senders can filter for verified carriers.",
                            style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = { nav(Screen.Verification) }) {
                            Text("Open verification centre")
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
            Button(onClick = { nav(Screen.TripForm()) }, Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Add, null); Spacer(Modifier.width(6.dp))
                Text("Post your train trip")
            }
            if (pendingRequests > 0) {
                Spacer(Modifier.height(8.dp))
                Text("$pendingRequests parcel request(s) waiting — open Bookings to respond.",
                    fontWeight = FontWeight.SemiBold, color = Teal)
            }
            SectionTitle("Your trips")
        }
        if (mine.isEmpty()) item {
            EmptyState("No trips yet",
                "Travelling Lucknow ↔ Delhi/Ghaziabad? Post your train and earn " +
                    "from spare luggage space.")
        }
        items(mine) { trip ->
            Column {
                TripCard(state, trip)
                if (trip.status == TripStatus.OPEN) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { nav(Screen.TripParcels(trip.id)) },
                            Modifier.weight(1f)) { Text("Matching parcels") }
                        OutlinedButton(onClick = { nav(Screen.TripForm(trip.id)) }) {
                            Text("Edit")
                        }
                        OutlinedButton(onClick = { vm.cancelTrip(trip.id) }) {
                            Text("Cancel")
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
fun TripFormScreen(vm: AppViewModel, state: AppState, tripId: String?, back: () -> Unit) {
    val me = state.activeProfile ?: return
    val existing = tripId?.let { state.trip(it) }
    var trainNumber by remember { mutableStateOf(existing?.trainNumber ?: "") }
    var trainName by remember { mutableStateOf(existing?.trainName ?: "") }
    var from by remember { mutableStateOf(existing?.fromStation ?: Stations.all[0]) }
    var to by remember { mutableStateOf(existing?.toStation ?: Stations.all[5]) }
    var date by remember { mutableStateOf(existing?.date ?: LocalDate.now().plusDays(1).toString()) }
    var departure by remember { mutableStateOf(existing?.departureTime ?: "") }
    var arrival by remember { mutableStateOf(existing?.arrivalTime ?: "") }
    var coachSeat by remember { mutableStateOf(existing?.coachSeat ?: "") }
    var capacity by remember { mutableStateOf(existing?.capacityKg?.toString() ?: "") }
    var maxValue by remember { mutableStateOf(existing?.maxParcelValueInr?.toString() ?: "5000") }
    var error by remember { mutableStateOf("") }

    LazyColumn(
        Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LabeledField("Train number", trainNumber, { trainNumber = it },
                    Modifier.weight(1f), placeholder = "12004",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                LabeledField("Train name", trainName, { trainName = it },
                    Modifier.weight(1f), placeholder = "Shatabdi Express")
            }
        }
        item {
            DropdownField("From station", from, Stations.all, { from = it })
            Spacer(Modifier.height(10.dp))
            DropdownField("To station", to, Stations.all, { to = it })
        }
        item { LabeledField("Travel date (yyyy-MM-dd)", date, { date = it }) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LabeledField("Departure (HH:mm)", departure, { departure = it },
                    Modifier.weight(1f), placeholder = "07:00")
                LabeledField("Arrival (HH:mm)", arrival, { arrival = it },
                    Modifier.weight(1f), placeholder = "13:30")
            }
        }
        item { LabeledField("Coach / seat (optional)", coachSeat, { coachSeat = it },
            placeholder = "B4 / 32") }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LabeledField("Spare capacity (kg)", capacity, { capacity = it },
                    Modifier.weight(1f),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                LabeledField("Max parcel value (₹)", maxValue, { maxValue = it },
                    Modifier.weight(1f),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            }
        }
        item {
            Text(
                "Only carry what fits your luggage allowance. Inspect every parcel openly, " +
                    "seal it with the app seal code, and reject anything undeclared or prohibited.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (error.isNotEmpty()) {
                Text(error, color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 8.dp))
            }
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    val cap = capacity.toDoubleOrNull()
                    error = when {
                        trainNumber.isBlank() -> "Enter your train number."
                        from == to -> "From and to stations must differ."
                        runCatching { LocalDate.parse(date) }.isFailure ->
                            "Enter the date as yyyy-MM-dd."
                        cap == null || cap <= 0 || cap > 20 ->
                            "Capacity must be between 0 and 20 kg."
                        else -> ""
                    }
                    if (error.isEmpty()) {
                        val trip = (existing ?: Trip(
                            carrierId = me.id, trainNumber = trainNumber,
                            fromStation = from, toStation = to, date = date,
                            capacityKg = cap!!
                        )).copy(
                            trainNumber = trainNumber.trim(), trainName = trainName.trim(),
                            fromStation = from, toStation = to, date = date,
                            departureTime = departure.trim(), arrivalTime = arrival.trim(),
                            coachSeat = coachSeat.trim(), capacityKg = cap!!,
                            maxParcelValueInr = maxValue.toIntOrNull() ?: 5000
                        )
                        vm.saveTrip(trip)
                        back()
                    }
                },
                Modifier.fillMaxWidth()
            ) { Text(if (existing == null) "Post trip" else "Save trip") }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
fun TripParcelsScreen(vm: AppViewModel, state: AppState, tripId: String, nav: (Screen) -> Unit) {
    val trip = state.trip(tripId)
    if (trip == null) {
        EmptyState("Trip not found", "This trip may have been removed."); return
    }
    val parcels = Matching.matchingParcels(trip, state.parcels)
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Spacer(Modifier.height(8.dp))
            TripCard(state, trip)
            SectionTitle("Parcels that fit your trip (${parcels.size})")
            Text(
                "Senders request carriers in RailHop. If a sender has already requested " +
                    "you, respond from Bookings.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (parcels.isEmpty()) item {
            EmptyState("No matching parcels",
                "No open parcel fits this route, date and capacity yet.")
        }
        items(parcels) { parcel ->
            val requested = state.bookings.any {
                it.parcelId == parcel.id && it.tripId == trip.id &&
                    BookingRules.isActive(it.status)
            }
            Column {
                ParcelCard(state, parcel)
                if (requested) {
                    Button(onClick = { nav(Screen.Bookings) }, Modifier.fillMaxWidth()) {
                        Text("Request received — respond in Bookings")
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

// ---- Bookings list ------------------------------------------------------------

@Composable
fun BookingsScreen(state: AppState, nav: (Screen) -> Unit) {
    val me = state.activeProfile ?: return
    var filter by remember { mutableStateOf("All") }
    val mine = state.bookings.filter { it.senderId == me.id || it.carrierId == me.id }
        .filter {
            when (filter) {
                "Sending" -> it.senderId == me.id
                "Carrying" -> it.carrierId == me.id
                "Active" -> BookingRules.isActive(it.status)
                else -> true
            }
        }
        .sortedByDescending { it.createdAt }

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("All", "Active", "Sending", "Carrying").forEach { f ->
                    FilterChip(
                        selected = filter == f, onClick = { filter = f },
                        label = { Text(f) }
                    )
                }
            }
        }
        if (mine.isEmpty()) item {
            EmptyState("No bookings here",
                "Requests you send or receive will appear here with full tracking, " +
                    "chat and OTP handover.")
        }
        items(mine) { booking ->
            BookingCard(state, booking) { nav(Screen.BookingDetail(booking.id)) }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}
