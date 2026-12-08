package com.example.pawconnect.user.service.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.pawconnect.ServiceNotificationHelper
import com.example.pawconnect.business.service.ui.AppointmentStatusBadge
import com.example.pawconnect.ui.components.PawConnectTopAppBar
import com.example.pawconnect.user.service.data.MalaysiaTime
import com.example.pawconnect.user.service.data.ServiceAppointmentStatus
import com.example.pawconnect.user.service.data.UserService
import com.example.pawconnect.user.service.data.UserServiceAppointment
import com.example.pawconnect.user.service.data.UserServiceUiState
import com.example.pawconnect.user.service.logic.UserServiceUiEvent
import com.example.pawconnect.user.service.logic.UserServiceViewModel

@Composable
fun UserServiceRoute(
    viewModel: UserServiceViewModel = viewModel(),
    onProfileClick: () -> Unit = {},
    showAppChrome: Boolean = true
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.onEvent(UserServiceUiEvent.OnRefresh)
    }

    // FR 8.3 / 7.4 - tell the user about status changes made by the provider or the system
    LaunchedEffect(uiState.myAppointments, uiState.isLoading) {
        if (!uiState.isLoading) {
            ServiceNotificationHelper.checkUserAppointmentUpdates(context, uiState.myAppointments)
        }
    }

    UserServiceShopScreen(
        state = uiState,
        onEvent = viewModel::onEvent,
        onProfileClick = onProfileClick,
        showAppChrome = showAppChrome
    )
}

@Composable
fun UserServiceShopScreen(
    state: UserServiceUiState,
    onEvent: (UserServiceUiEvent) -> Unit,
    onProfileClick: () -> Unit,
    showAppChrome: Boolean,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Packages, 1 = My Bookings
    var inspectingService by remember { mutableStateOf<UserService?>(null) }
    var bookingService by remember { mutableStateOf<UserService?>(null) }
    var reschedulingAppointment by remember { mutableStateOf<UserServiceAppointment?>(null) }
    var appointmentPendingCancel by remember { mutableStateOf<UserServiceAppointment?>(null) }
    var showPastBookings by remember { mutableStateOf(false) }
    var sortMenuExpanded by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.errorMessage, state.successMessage) {
        val msg = state.errorMessage ?: state.successMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            onEvent(UserServiceUiEvent.OnDismissMessage)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            if (showAppChrome) {
                PawConnectTopAppBar(
                    subtitle = "Pet-Care Services",
                    initials = "U",
                    onProfileClick = onProfileClick
                )
            }

            if (state.isLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                // Header Banner
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = "💈 Pet-Care Service Packages",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Browse grooming, veterinary, boarding & training services from verified providers.",
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                            fontSize = 13.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Navigation Tabs: Care Packages vs My Bookings
                TabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Care Packages (${state.services.size})", fontWeight = FontWeight.Bold) }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("My Bookings (${state.upcomingAppointments().size})", fontWeight = FontWeight.Bold) }
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (selectedTab == 0) {
                    // Search Bar & Sort Dropdown
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = state.searchText,
                            onValueChange = { onEvent(UserServiceUiEvent.OnSearchTextChange(it)) },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text("Search services or providers...", fontSize = 12.sp) },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            shape = RoundedCornerShape(14.dp),
                            singleLine = true
                        )

                        Box {
                            Surface(
                                onClick = { sortMenuExpanded = true },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Sort, contentDescription = "Sort", tint = MaterialTheme.colorScheme.onSecondaryContainer)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Sort",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }

                            DropdownMenu(
                                expanded = sortMenuExpanded,
                                onDismissRequest = { sortMenuExpanded = false }
                            ) {
                                state.sortOptions.forEach { option ->
                                    DropdownMenuItem(
                                        text = { Text(option) },
                                        onClick = {
                                            onEvent(UserServiceUiEvent.OnSortOptionSelected(option))
                                            sortMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Care Categories Chips
                    Text(text = "Care Categories", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        state.categories.forEach { category ->
                            FilterChip(
                                selected = state.selectedCategory == category,
                                onClick = { onEvent(UserServiceUiEvent.OnCategorySelected(category)) },
                                label = { Text(text = category, maxLines = 1) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // Packages Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = "Available Services", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        if (state.selectedSortOption != "Default") {
                            Text(
                                text = state.selectedSortOption,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    val filtered = state.filteredServices
                    if (filtered.isEmpty()) {
                        Text(
                            text = if (state.isLoading) "Loading care packages..." else "No service packages match your search.",
                            modifier = Modifier.padding(vertical = 24.dp),
                            color = Color.Gray
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            filtered.forEach { service ->
                                UserServiceCard(
                                    service = service,
                                    onInspectSchedule = { inspectingService = service },
                                    onBookClick = { bookingService = service }
                                )
                            }
                        }
                    }
                } else {
                    // MY BOOKINGS TAB - FR 8.4 upcoming and past appointments
                    val nowKey = MalaysiaTime.nowKey()
                    val upcoming = state.upcomingAppointments(nowKey)
                    val past = state.pastAppointments(nowKey)

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !showPastBookings,
                            onClick = { showPastBookings = false },
                            label = { Text("Upcoming (${upcoming.size})") }
                        )
                        FilterChip(
                            selected = showPastBookings,
                            onClick = { showPastBookings = true },
                            label = { Text("Past (${past.size})") }
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))

                    val shown = if (showPastBookings) past else upcoming
                    if (shown.isEmpty()) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("📅", fontSize = 42.sp)
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    if (showPastBookings) "No past appointments." else "No upcoming appointments.",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text("Choose a service in 'Care Packages' and tap 'Book Service' to schedule.", color = Color.Gray, fontSize = 13.sp)
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            shown.forEach { appointment ->
                                CustomerAppointmentCard(
                                    appointment = appointment,
                                    nowKey = nowKey,
                                    // a deactivated service has no open slots, so only active ones can be rescheduled
                                    canReschedule = state.services.any { it.id == appointment.serviceId },
                                    onRescheduleClick = { reschedulingAppointment = appointment },
                                    onCancelClick = { appointmentPendingCancel = appointment }
                                )
                            }
                        }
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }

    inspectingService?.let { service ->
        UserServiceDetailDialog(
            service = service,
            onDismissRequest = { inspectingService = null }
        )
    }

    // FR 8.1 / 8.2 - book; the dialog stays open until the database answers
    bookingService?.let { service ->
        BookServiceDialog(
            service = service,
            isSubmitting = state.isSubmittingBooking,
            submitError = state.bookingError,
            onDismissRequest = {
                bookingService = null
                onEvent(UserServiceUiEvent.OnClearBookingError)
            },
            onSubmit = { date, startTime, petName, remarks ->
                onEvent(UserServiceUiEvent.OnBookService(service, date, startTime, petName, remarks))
            },
            onClearError = { onEvent(UserServiceUiEvent.OnClearBookingError) }
        )
    }

    // FR 8.5 - reschedule to another open slot
    reschedulingAppointment?.let { appointment ->
        state.services.firstOrNull { it.id == appointment.serviceId }?.let { service ->
            BookServiceDialog(
                service = service,
                rescheduling = appointment,
                isSubmitting = state.isSubmittingBooking,
                submitError = state.bookingError,
                onDismissRequest = {
                    reschedulingAppointment = null
                    onEvent(UserServiceUiEvent.OnClearBookingError)
                },
                onSubmit = { date, startTime, _, _ ->
                    onEvent(UserServiceUiEvent.OnRescheduleAppointment(appointment, date, startTime))
                },
                onClearError = { onEvent(UserServiceUiEvent.OnClearBookingError) }
            )
        }
    }

    // FR 8.2 - confirmation with the reference number (after booking or rescheduling)
    state.bookingConfirmation?.let { appointment ->
        LaunchedEffect(appointment) {
            bookingService = null
            reschedulingAppointment = null
            selectedTab = 1
            showPastBookings = false
        }
        BookingConfirmationDialog(
            appointment = appointment,
            onDismiss = { onEvent(UserServiceUiEvent.OnDismissBookingConfirmation) }
        )
    }

    // FR 8.6
    appointmentPendingCancel?.let { appointment ->
        AlertDialog(
            onDismissRequest = { appointmentPendingCancel = null },
            title = { Text("Cancel appointment?") },
            text = { Text("Cancel booking #${appointment.appointmentId} for ${appointment.serviceName} on ${appointment.appointmentDate} at ${appointment.startTime}? The slot will be released.") },
            confirmButton = {
                TextButton(onClick = {
                    onEvent(UserServiceUiEvent.OnCancelAppointment(appointment.appointmentId))
                    appointmentPendingCancel = null
                }) {
                    Text("Yes, cancel", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { appointmentPendingCancel = null }) { Text("Keep it") } }
        )
    }
}

@Composable
private fun CustomerAppointmentCard(
    appointment: UserServiceAppointment,
    nowKey: String,
    canReschedule: Boolean,
    onRescheduleClick: () -> Unit,
    onCancelClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = appointment.serviceName, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Storefront, contentDescription = null, modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            "${appointment.providerName.ifBlank { "Provider" }} • Ref #${appointment.appointmentId}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                AppointmentStatusBadge(appointment)
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "${appointment.appointmentDate}, ${appointment.formattedTimeRange}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                Text(text = "RM %.2f".format(appointment.fee), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }

            Text(text = "Pet: ${appointment.petName}", fontSize = 12.sp)
            if (appointment.remarks.isNotBlank()) {
                Text(text = appointment.remarks, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (appointment.status == ServiceAppointmentStatus.CANCELLED) {
                Text(text = appointment.statusDescription, fontSize = 11.sp, color = MaterialTheme.colorScheme.error)
            }

            if (appointment.canCancel(nowKey)) {
                Spacer(modifier = Modifier.height(4.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (appointment.canReschedule(nowKey) && canReschedule) {
                        OutlinedButton(onClick = onRescheduleClick, modifier = Modifier.weight(1f), shape = RoundedCornerShape(8.dp)) {
                            Text("Reschedule", fontSize = 11.sp)
                        }
                    }
                    OutlinedButton(
                        onClick = onCancelClick,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Cancel", fontSize = 11.sp)
                    }
                }
            }
        }
    }
}
