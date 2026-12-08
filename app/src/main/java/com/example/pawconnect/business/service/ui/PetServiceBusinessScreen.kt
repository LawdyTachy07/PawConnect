package com.example.pawconnect.business.service.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Pets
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
import com.example.pawconnect.business.service.data.BusinessService
import com.example.pawconnect.business.service.data.PetServiceUiState
import com.example.pawconnect.business.service.logic.PetServiceBusinessViewModel
import com.example.pawconnect.user.service.data.MalaysiaTime
import com.example.pawconnect.user.service.data.ServiceAppointmentStatus
import com.example.pawconnect.user.service.data.UserServiceAppointment

@Composable
fun PetServiceBusinessRoute(
    viewModel: PetServiceBusinessViewModel = viewModel(),
    onEditorOpenChange: (Boolean) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.onEvent(PetServiceUiEvent.OnRefresh)
    }

    LaunchedEffect(uiState.appointments, uiState.isLoading) {
        if (!uiState.isLoading) {
            ServiceNotificationHelper.checkBusinessAppointmentUpdates(context, uiState.appointments)
        }
    }

    PetServiceBusinessScreen(
        state = uiState,
        onEvent = viewModel::onEvent,
        onEditorOpenChange = onEditorOpenChange
    )
}

/** A status change that needs a second tap to confirm */
private data class PendingStatusChange(val appointment: UserServiceAppointment, val status: ServiceAppointmentStatus)

@Composable
fun PetServiceBusinessScreen(
    state: PetServiceUiState,
    onEvent: (PetServiceUiEvent) -> Unit,
    onEditorOpenChange: (Boolean) -> Unit = {}
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Services, 1 = Bookings
    var showPastBookings by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    var showAddEditScreen by remember { mutableStateOf(false) }
    var editingService by remember { mutableStateOf<BusinessService?>(null) }
    var servicePendingDelete by remember { mutableStateOf<BusinessService?>(null) }
    var statusChangeToConfirm by remember { mutableStateOf<PendingStatusChange?>(null) }

    val nowKey = MalaysiaTime.nowKey()
    val upcoming = state.upcomingAppointments(nowKey)
    val past = state.pastAppointments(nowKey)

    LaunchedEffect(showAddEditScreen) {
        onEditorOpenChange(showAddEditScreen)
    }

    LaunchedEffect(state.errorMessage, state.successMessage, showAddEditScreen) {
        if (showAddEditScreen) return@LaunchedEffect
        val message = state.errorMessage ?: state.successMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            onEvent(PetServiceUiEvent.OnDismissMessage)
        }
    }

    LaunchedEffect(state.isServiceSaved) {
        if (state.isServiceSaved) {
            showAddEditScreen = false
            editingService = null
            onEvent(PetServiceUiEvent.OnServiceSavedHandled)
        }
    }

    BackHandler(enabled = showAddEditScreen) {
        showAddEditScreen = false
        editingService = null
    }

    if (showAddEditScreen) {
        AddEditServiceScreen(
            existingService = editingService,
            otherServiceNames = state.services.filter { it.id != editingService?.id }.map { it.name },
            onBackClick = {
                showAddEditScreen = false
                editingService = null
            },
            isSaving = state.isSaving,
            saveError = state.errorMessage,
            onSaveService = { service -> onEvent(PetServiceUiEvent.OnSaveService(service)) }
        )
        return
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            if (state.isLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            Column {
                Text(text = "Pet-Care Services", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text(text = "Publish and manage your care packages and customer bookings", color = Color.Gray, fontSize = 14.sp)
            }

            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Services (${state.totalServices})", fontWeight = FontWeight.Bold) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Bookings (${upcoming.size})", fontWeight = FontWeight.Bold) }
                )
            }

            if (selectedTab == 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(text = "Service Catalog", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text(text = "${state.totalServices} active service(s)", color = Color.Gray, fontSize = 13.sp)
                    }
                    Button(onClick = {
                        editingService = null
                        showAddEditScreen = true
                    }) {
                        Text("+ Publish")
                    }
                }

                if (state.services.isEmpty()) {
                    EmptyCard("✂️", "No pet-care services published yet.", "Tap '+ Publish' to add grooming, veterinary, boarding or training services.")
                } else {
                    state.activeServices.forEach { service ->
                        ServiceListingCard(
                            service = service,
                            onEditClick = {
                                editingService = service
                                showAddEditScreen = true
                            },
                            onDeleteClick = { servicePendingDelete = service }
                        )
                    }
                    if (state.inactiveServices.isNotEmpty()) {
                        Text(text = "Deactivated Services", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                        state.inactiveServices.forEach { service -> ServiceListingCard(service = service) }
                    }
                }
            } else {
                // FR 8.4 - upcoming and past bookings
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

                val shown = if (showPastBookings) past else upcoming
                if (shown.isEmpty()) {
                    if (showPastBookings) EmptyCard("📅", "No past bookings.", "Completed, cancelled and rejected bookings will appear here.")
                    else EmptyCard("📅", "No upcoming bookings.", "New bookings from users will appear here for you to confirm or reject.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        shown.forEach { appointment ->
                            BusinessAppointmentCard(
                                appointment = appointment,
                                nowKey = nowKey,
                                onStatusChange = { status ->
                                    if (status == ServiceAppointmentStatus.CONFIRMED || status == ServiceAppointmentStatus.COMPLETED) {
                                        onEvent(PetServiceUiEvent.OnUpdateAppointmentStatus(appointment.appointmentId, status))
                                    } else {
                                        statusChangeToConfirm = PendingStatusChange(appointment, status)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // FR 7.5
    servicePendingDelete?.let { service ->
        AlertDialog(
            onDismissRequest = { servicePendingDelete = null },
            title = { Text("Remove Care Service?") },
            text = {
                Text(
                    "Remove '${service.name}'? Users will no longer see it.\n\n" +
                        "• Never booked: the service is deleted.\n" +
                        "• Has booking history: it is deactivated and its history is kept.\n" +
                        "• Has upcoming Pending or Confirmed bookings: it cannot be removed yet."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onEvent(PetServiceUiEvent.OnDeleteService(service.id))
                    servicePendingDelete = null
                }) {
                    Text("Remove", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { servicePendingDelete = null }) { Text("Keep") } }
        )
    }

    // FR 8.3 / 8.6 / 8.7 - Reject, Cancel and No-Show need a second tap
    statusChangeToConfirm?.let { change ->
        val (title, body) = when (change.status) {
            ServiceAppointmentStatus.REJECTED -> "Reject booking?" to "Reject booking #${change.appointment.appointmentId}? The customer will be notified."
            ServiceAppointmentStatus.CANCELLED -> "Cancel booking?" to "Cancel booking #${change.appointment.appointmentId}? The slot will be released and the customer notified."
            ServiceAppointmentStatus.NO_SHOW -> "Mark as No-Show?" to "Mark booking #${change.appointment.appointmentId} as a no-show? The customer will be notified."
            else -> "Update booking?" to "Change booking #${change.appointment.appointmentId} to ${change.status.label}?"
        }
        AlertDialog(
            onDismissRequest = { statusChangeToConfirm = null },
            title = { Text(title) },
            text = { Text(body) },
            confirmButton = {
                TextButton(onClick = {
                    onEvent(PetServiceUiEvent.OnUpdateAppointmentStatus(change.appointment.appointmentId, change.status))
                    statusChangeToConfirm = null
                }) {
                    Text("Yes, ${change.status.label}", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { statusChangeToConfirm = null }) { Text("Back") } }
        )
    }

    // FR 7.4 - bookings that no longer fit the edited schedule
    if (state.bookingsOutsideSchedule.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { onEvent(PetServiceUiEvent.OnKeepBookingsOutsideSchedule) },
            title = { Text("Bookings outside the new schedule") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("These upcoming bookings no longer fit the service's days or hours:")
                    state.bookingsOutsideSchedule.forEach { appt ->
                        Text(
                            "• #${appt.appointmentId} - ${appt.customerName} (${appt.petName}), ${appt.appointmentDate} ${appt.formattedTimeRange} (${appt.status.label})",
                            fontSize = 13.sp
                        )
                    }
                    Text("Cancel them now? The customers will be notified.", fontWeight = FontWeight.SemiBold)
                }
            },
            confirmButton = {
                TextButton(onClick = { onEvent(PetServiceUiEvent.OnCancelBookingsOutsideSchedule) }) {
                    Text("Cancel these bookings", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { onEvent(PetServiceUiEvent.OnKeepBookingsOutsideSchedule) }) { Text("Keep them") }
            }
        )
    }
}

@Composable
private fun EmptyCard(emoji: String, title: String, subtitle: String) {
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(emoji, fontSize = 42.sp)
            Spacer(modifier = Modifier.height(10.dp))
            Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Spacer(modifier = Modifier.height(6.dp))
            Text(subtitle, color = Color.Gray, fontSize = 13.sp)
        }
    }
}

@Composable
fun AppointmentStatusBadge(appointment: UserServiceAppointment) {
    val (bgColor, textColor) = when (appointment.status) {
        ServiceAppointmentStatus.PENDING -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        ServiceAppointmentStatus.CONFIRMED -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        ServiceAppointmentStatus.COMPLETED -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.primary
        ServiceAppointmentStatus.REJECTED,
        ServiceAppointmentStatus.CANCELLED,
        ServiceAppointmentStatus.NO_SHOW -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    }
    Surface(shape = RoundedCornerShape(8.dp), color = bgColor) {
        Text(
            text = appointment.status.label,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = textColor
        )
    }
}

@Composable
private fun BusinessAppointmentCard(
    appointment: UserServiceAppointment,
    nowKey: String,
    onStatusChange: (ServiceAppointmentStatus) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = appointment.serviceName, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(text = "Booking #${appointment.appointmentId}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Pets, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = appointment.petName, fontSize = 12.sp)
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = "Booked by ${appointment.customerName}", fontSize = 12.sp)
            }

            if (appointment.remarks.isNotBlank()) {
                Text(text = "Notes: ${appointment.remarks}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (appointment.status == ServiceAppointmentStatus.CANCELLED) {
                Text(text = appointment.statusDescription, fontSize = 11.sp, color = MaterialTheme.colorScheme.error)
            }

            val actions = buildList {
                if (appointment.canConfirmOrReject(nowKey)) {
                    add(ServiceAppointmentStatus.CONFIRMED)
                    add(ServiceAppointmentStatus.REJECTED)
                }
                if (appointment.canCancel(nowKey)) add(ServiceAppointmentStatus.CANCELLED) // FR 8.6
                if (appointment.canMarkCompleted(nowKey)) add(ServiceAppointmentStatus.COMPLETED)
                if (appointment.canMarkNoShow(nowKey)) add(ServiceAppointmentStatus.NO_SHOW)
            }

            if (actions.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    actions.forEach { status ->
                        val label = when (status) {
                            ServiceAppointmentStatus.CONFIRMED -> "Confirm"
                            ServiceAppointmentStatus.REJECTED -> "Reject"
                            ServiceAppointmentStatus.CANCELLED -> "Cancel"
                            ServiceAppointmentStatus.COMPLETED -> "Completed"
                            ServiceAppointmentStatus.NO_SHOW -> "No-Show"
                            ServiceAppointmentStatus.PENDING -> ""
                        }
                        val positive = status == ServiceAppointmentStatus.CONFIRMED || status == ServiceAppointmentStatus.COMPLETED
                        if (positive) {
                            Button(onClick = { onStatusChange(status) }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(8.dp)) {
                                Text(label, fontSize = 11.sp)
                            }
                        } else {
                            OutlinedButton(
                                onClick = { onStatusChange(status) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                            ) {
                                Text(label, fontSize = 11.sp)
                            }
                        }
                    }
                }
            } else if (appointment.status == ServiceAppointmentStatus.PENDING) {
                // FR 8.9 - the database cancels it automatically
                Text("Not confirmed before its start time - it is being cancelled automatically.", fontSize = 11.sp, color = Color.Gray)
            }
        }
    }
}
