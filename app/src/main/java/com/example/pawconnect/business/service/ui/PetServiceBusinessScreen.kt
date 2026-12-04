package com.example.pawconnect.business.service.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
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
import com.example.pawconnect.ShopNotificationHelper
import com.example.pawconnect.business.service.data.BusinessService
import com.example.pawconnect.business.service.data.PetServiceUiState
import com.example.pawconnect.business.service.logic.PetServiceBusinessViewModel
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
            ShopNotificationHelper.checkBusinessAppointmentUpdates(context, uiState.appointments)
        }
    }

    PetServiceBusinessScreen(
        state = uiState,
        onEvent = viewModel::onEvent,
        onEditorOpenChange = onEditorOpenChange
    )
}

@Composable
fun PetServiceBusinessScreen(
    state: PetServiceUiState,
    onEvent: (PetServiceUiEvent) -> Unit,
    onEditorOpenChange: (Boolean) -> Unit = {}
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Services, 1 = Booked Appointments
    val services = state.services
    val snackbarHostState = remember { SnackbarHostState() }

    var showAddEditScreen by remember { mutableStateOf(false) }
    var editingService by remember { mutableStateOf<BusinessService?>(null) }
    var servicePendingDelete by remember { mutableStateOf<BusinessService?>(null) }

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
            otherServiceNames = services.filter { it.id != editingService?.id }.map { it.name },
            onBackClick = {
                showAddEditScreen = false
                editingService = null
            },
            isSaving = state.isSaving,
            saveError = state.errorMessage,
            onSaveService = { service ->
                onEvent(PetServiceUiEvent.OnSaveService(service))
            }
        )
        return
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { paddingValues ->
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
                Text(
                    text = "Pet-Care Services",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Publish and manage your care packages and customer bookings",
                    color = Color.Gray,
                    fontSize = 14.sp
                )
            }

            // Tab Selector: Active Services vs Booked Appointments
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Active Services (${services.size})", fontWeight = FontWeight.Bold) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Booked Appointments (${state.appointments.size})", fontWeight = FontWeight.Bold) }
                )
            }

            if (selectedTab == 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Service Catalog",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${state.totalServices} service packages published",
                            color = Color.Gray,
                            fontSize = 13.sp
                        )
                    }

                    Button(
                        onClick = {
                            editingService = null
                            showAddEditScreen = true
                        }
                    ) {
                        Text("+ Publish")
                    }
                }

                if (services.isEmpty()) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("✂️", fontSize = 42.sp)
                            Spacer(modifier = Modifier.height(10.dp))
                            Text("No pet-care services published yet.", fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("Tap '+ Publish' to add grooming, bathing, or boarding packages.", color = Color.Gray, fontSize = 13.sp)
                        }
                    }
                } else {
                    services.forEach { service ->
                        ServiceListingCard(
                            service = service,
                            onEditClick = {
                                editingService = service
                                showAddEditScreen = true
                            },
                            onDeleteClick = {
                                servicePendingDelete = service
                            }
                        )
                    }
                }
            } else {
                // BOOKED APPOINTMENTS TAB
                Text(text = "Customer Service Bookings", fontSize = 20.sp, fontWeight = FontWeight.Bold)

                if (state.appointments.isEmpty()) {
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
                            Text("No customer appointments yet.", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("Appointments booked by users will appear here for you to confirm.", color = Color.Gray, fontSize = 13.sp)
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        state.appointments.forEach { appointment ->
                            BusinessAppointmentCard(
                                appointment = appointment,
                                onConfirm = {
                                    onEvent(PetServiceUiEvent.OnUpdateAppointmentStatus(appointment.appointmentId, ServiceAppointmentStatus.CONFIRMED))
                                },
                                onComplete = {
                                    onEvent(PetServiceUiEvent.OnUpdateAppointmentStatus(appointment.appointmentId, ServiceAppointmentStatus.COMPLETED))
                                },
                                onCancel = {
                                    onEvent(PetServiceUiEvent.OnUpdateAppointmentStatus(appointment.appointmentId, ServiceAppointmentStatus.CANCELLED))
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    servicePendingDelete?.let { service ->
        AlertDialog(
            onDismissRequest = { servicePendingDelete = null },
            title = { Text("Remove Care Service?") },
            text = { Text("Are you sure you want to remove '${service.name}' from active listings? Users will no longer see this package.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onEvent(PetServiceUiEvent.OnDeleteService(service.id))
                        servicePendingDelete = null
                    }
                ) {
                    Text("Remove", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { servicePendingDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun BusinessAppointmentCard(
    appointment: UserServiceAppointment,
    onConfirm: () -> Unit,
    onComplete: () -> Unit,
    onCancel: () -> Unit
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
                Column {
                    Text(
                        text = appointment.serviceName,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Storefront, contentDescription = null, modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = "Booking #${appointment.appointmentId}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                val (bgColor, textColor) = when (appointment.status) {
                    ServiceAppointmentStatus.PENDING -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
                    ServiceAppointmentStatus.CONFIRMED -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
                    ServiceAppointmentStatus.COMPLETED -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.primary
                    ServiceAppointmentStatus.CANCELLED -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = bgColor
                ) {
                    Text(
                        text = appointment.status.label,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                }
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
                    Text(text = "${appointment.appointmentDate} at ${appointment.startTime}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }

                Text(text = "RM %.2f".format(appointment.fee), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }

            if (appointment.remarks.isNotBlank()) {
                Text(text = appointment.remarks, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Action buttons for business partner
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when (appointment.status) {
                    ServiceAppointmentStatus.PENDING -> {
                        Button(
                            onClick = onConfirm,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Confirm Booking", fontSize = 11.sp)
                        }
                        OutlinedButton(
                            onClick = onCancel,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                        ) {
                            Text("Decline", fontSize = 11.sp)
                        }
                    }
                    ServiceAppointmentStatus.CONFIRMED -> {
                        Button(
                            onClick = onComplete,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary)
                        ) {
                            Text("Mark Completed", fontSize = 11.sp)
                        }
                        OutlinedButton(
                            onClick = onCancel,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                        ) {
                            Text("Cancel", fontSize = 11.sp)
                        }
                    }
                    else -> {
                        Text(
                            text = "Appointment ${appointment.status.label.lowercase()}",
                            fontSize = 12.sp,
                            color = Color.Gray,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}
