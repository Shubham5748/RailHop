package com.railhop.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.railhop.app.viewmodel.AppViewModel

sealed interface Screen {
    data object Home : Screen
    data object Send : Screen
    data object Carry : Screen
    data object Bookings : Screen
    data object Profile : Screen
    data object Activity : Screen
    data object Admin : Screen
    data object Verification : Screen
    data object ProfileEdit : Screen
    data class ParcelForm(val parcelId: String? = null) : Screen
    data class TripForm(val tripId: String? = null) : Screen
    data class Matches(val parcelId: String) : Screen
    data class TripParcels(val tripId: String) : Screen
    data class BookingDetail(val bookingId: String) : Screen
}

private data class Tab(val screen: Screen, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab(Screen.Home, "Home", Icons.Filled.Home),
    Tab(Screen.Send, "Send", Icons.Filled.Inventory2),
    Tab(Screen.Carry, "Carry", Icons.Filled.Train),
    Tab(Screen.Bookings, "Bookings", Icons.Filled.ReceiptLong),
    Tab(Screen.Profile, "Profile", Icons.Filled.Person)
)

fun screenTitle(screen: Screen): String = when (screen) {
    Screen.Home -> "RailHop"
    Screen.Send -> "Send a parcel"
    Screen.Carry -> "Carry & earn"
    Screen.Bookings -> "Bookings"
    Screen.Profile -> "Profile"
    Screen.Activity -> "Activity"
    Screen.Admin -> "Admin"
    Screen.Verification -> "Verification centre"
    Screen.ProfileEdit -> "Edit profile"
    is Screen.ParcelForm -> if (screen.parcelId == null) "New parcel" else "Edit parcel"
    is Screen.TripForm -> if (screen.tripId == null) "Post a trip" else "Edit trip"
    is Screen.Matches -> "Matching carriers"
    is Screen.TripParcels -> "Parcels for your trip"
    is Screen.BookingDetail -> "Booking details"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RailHopApp(vm: AppViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val loaded by vm.loaded.collectAsStateWithLifecycle()
    var backStack by remember { mutableStateOf<List<Screen>>(listOf(Screen.Home)) }
    val screen = backStack.last()
    val nav: (Screen) -> Unit = { backStack = backStack + it }
    val back: () -> Unit = { if (backStack.size > 1) backStack = backStack.dropLast(1) }
    val goTab: (Screen) -> Unit = { backStack = listOf(it) }

    val unread = state.activeProfile?.let { p ->
        state.notifications.count { it.profileId == p.id && !it.read }
    } ?: 0

    RailHopTheme {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(screenTitle(screen), fontWeight = FontWeight.Bold)
                            if (screen == Screen.Home) {
                                Text(
                                    "Home to hostel, today itself",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    navigationIcon = {
                        if (backStack.size > 1) {
                            IconButton(onClick = back) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = { nav(Screen.Activity) }) {
                            BadgedBox(badge = {
                                if (unread > 0) Badge { Text("$unread") }
                            }) {
                                Icon(Icons.Filled.Notifications, contentDescription = "Activity")
                            }
                        }
                        IconButton(onClick = { nav(Screen.Admin) }) {
                            Icon(Icons.Filled.AdminPanelSettings, contentDescription = "Admin")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                NavigationBar {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = screen == tab.screen,
                            onClick = { goTab(tab.screen) },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        ) { padding ->
            Box(Modifier.padding(padding).fillMaxSize()) {
                when {
                    !loaded -> Box(Modifier.fillMaxSize(), contentAlignment =
                        androidx.compose.ui.Alignment.Center) { CircularProgressIndicator() }
                    state.activeProfile == null && screen !is Screen.ProfileEdit &&
                        screen != Screen.Admin ->
                        OnboardingScreen(vm, nav)
                    else -> when (screen) {
                        Screen.Home -> HomeScreen(vm, state, nav, goTab)
                        Screen.Send -> SendScreen(vm, state, nav)
                        Screen.Carry -> CarryScreen(vm, state, nav)
                        Screen.Bookings -> BookingsScreen(state, nav)
                        Screen.Profile -> ProfileScreen(vm, state, nav)
                        Screen.Activity -> ActivityScreen(vm, state, nav)
                        Screen.Admin -> AdminScreen(vm, state, nav)
                        Screen.Verification -> VerificationScreen(vm, state)
                        Screen.ProfileEdit -> ProfileEditScreen(vm, state, back)
                        is Screen.ParcelForm -> ParcelFormScreen(vm, state, screen.parcelId, back, nav)
                        is Screen.TripForm -> TripFormScreen(vm, state, screen.tripId, back)
                        is Screen.Matches -> MatchesScreen(vm, state, screen.parcelId, nav)
                        is Screen.TripParcels -> TripParcelsScreen(vm, state, screen.tripId, nav)
                        is Screen.BookingDetail -> BookingDetailScreen(vm, state, screen.bookingId)
                    }
                }
            }
        }
    }
}
