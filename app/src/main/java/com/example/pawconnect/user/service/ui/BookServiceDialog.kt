package com.example.pawconnect.user.service.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.pawconnect.data.remote.dto.OpenSlotDto
import com.example.pawconnect.data.repository.AppointmentRepository
import com.example.pawconnect.user.service.data.MalaysiaTime
import com.example.pawconnect.user.service.data.UserService
import com.example.pawconnect.user.service.data.UserServiceAppointment

private const val MAX_PET_NAME = 50
private const val MAX_REMARKS = 255

/**
 * FR 8.1 - book a service: a date on one of its available days, a slot from the open slots,
 * the pet's name and care notes.
 * FR 8.5 - when [rescheduling] is given, the same dialog moves that booking to another open slot.
 * The slots come from the database (Smart Appointment Scheduling), which checks the slot again on save (FR 8.8).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BookServiceDialog(
    service: UserService,
    rescheduling: UserServiceAppointment? = null,
    isSubmitting: Boolean = false,
    submitError: String? = null,
    appointmentRepository: AppointmentRepository = remember { AppointmentRepository() },
    onDismissRequest: () -> Unit,
    onSubmit: (date: String, startTime: String, petName: String, remarks: String) -> Unit,
    onClearError: () -> Unit = {}
) {
    val isReschedule = rescheduling != null
    val today = remember { MalaysiaTime.today() }

    var selectedDate by remember { mutableStateOf(MalaysiaTime.firstAvailableDate(service.availableDays)) }
    var showDatePicker by remember { mutableStateOf(false) }
    var selectedSlot by remember { mutableStateOf<String?>(null) }

    var slots by remember { mutableStateOf<List<OpenSlotDto>>(emptyList()) }
    var slotsError by remember { mutableStateOf<String?>(null) }
    var isLoadingSlots by remember { mutableStateOf(false) }
    var reloadKey by remember { mutableIntStateOf(0) }

    var petName by remember { mutableStateOf("") }
    var petType by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var petNameError by remember { mutableStateOf<String?>(null) }

    // Only today (Malaysia time) or later, and only the service's available days
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = MalaysiaTime.utcMillisOfDate(selectedDate),
        selectableDates = remember(service.availableDays) {
            object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                    MalaysiaTime.dateOfUtcMillis(utcTimeMillis) >= today &&
                        MalaysiaTime.dayCodeOfUtcMillis(utcTimeMillis) in service.availableDays
            }
        }
    )

    // Reload the slots when the date changes, and after a failed save (the slot may have just filled up)
    LaunchedEffect(selectedDate, reloadKey) {
        isLoadingSlots = true
        slotsError = null
        appointmentRepository.fetchOpenSlots(service.id, selectedDate, rescheduling?.appointmentId)
            .onSuccess { result ->
                slots = result
                if (result.none { it.isOpen && MalaysiaTime.hhmm(it.slotStart) == selectedSlot }) selectedSlot = null
            }
            .onFailure { e ->
                slots = emptyList()
                slotsError = e.message
            }
        isLoadingSlots = false
    }
    LaunchedEffect(submitError) {
        if (submitError != null) reloadKey++
    }

    val remarks = buildString {
        if (petType.isNotBlank()) append("Pet type: ${petType.trim()}")
        if (notes.isNotBlank()) {
            if (isNotEmpty()) append(" | ")
            append(notes.trim())
        }
    }

    Dialog(onDismissRequest = { if (!isSubmitting) onDismissRequest() }) {
        Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isReschedule) "Reschedule #${rescheduling?.appointmentId}" else "Book Pet Care Service",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(onClick = onDismissRequest, enabled = !isSubmitting, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(text = service.name, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Storefront, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${service.providerName} • RM %.2f • ${service.formattedDuration}".format(service.fee),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(text = "Open ${service.formattedSchedule}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (isReschedule) {
                            Text(
                                text = "Currently ${rescheduling?.appointmentDate}, ${rescheduling?.formattedTimeRange}. A rescheduled booking goes back to Pending until the provider confirms it.",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Text("1. Date *", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                OutlinedButton(onClick = { showDatePicker = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "$selectedDate (${MalaysiaTime.dayCode(selectedDate)})",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    Text("Change", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("2. Time slot *", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    if (isLoadingSlots) {
                        Spacer(modifier = Modifier.width(8.dp))
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                    }
                }
                when {
                    slotsError != null -> Text(slotsError!!, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                    !isLoadingSlots && slots.isEmpty() -> Text("No time slots on this date.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    !isLoadingSlots && slots.none { it.isOpen } ->
                        Text("All slots on this date are full or have passed. Please choose another date.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    slots.forEach { slot ->
                        val start = MalaysiaTime.hhmm(slot.slotStart)
                        val note = when {
                            slot.isOpen && slot.capacity > 1 -> " (${slot.placesLeft} left)"
                            slot.isOpen -> ""
                            slot.placesLeft == 0 -> " (Full)"
                            else -> " (Passed)"
                        }
                        FilterChip(
                            selected = selectedSlot == start,
                            enabled = slot.isOpen && !isSubmitting,
                            onClick = {
                                selectedSlot = start
                                onClearError()
                            },
                            label = { Text("$start$note", fontSize = 12.sp) },
                            leadingIcon = { Icon(Icons.Default.AccessTime, contentDescription = null, modifier = Modifier.size(14.dp)) }
                        )
                    }
                }

                if (!isReschedule) {
                    Text("3. Pet details", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = petName,
                            onValueChange = {
                                if (it.length <= MAX_PET_NAME) petName = it
                                petNameError = null
                            },
                            label = { Text("Pet Name *") },
                            placeholder = { Text("e.g. Milo") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            isError = petNameError != null,
                            supportingText = { petNameError?.let { Text(it, color = MaterialTheme.colorScheme.error) } },
                            shape = RoundedCornerShape(12.dp)
                        )
                        OutlinedTextField(
                            value = petType,
                            onValueChange = { petType = it },
                            label = { Text("Breed / Type") },
                            placeholder = { Text("e.g. Poodle") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Care notes (optional)") },
                        placeholder = { Text("e.g. Sensitive skin, handle gently") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        isError = remarks.length > MAX_REMARKS,
                        supportingText = {
                            Text(
                                "${remarks.length}/$MAX_REMARKS",
                                color = if (remarks.length > MAX_REMARKS) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        shape = RoundedCornerShape(12.dp)
                    )
                }

                submitError?.let { msg ->
                    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                        Text(msg, modifier = Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onErrorContainer, fontSize = 13.sp)
                    }
                }

                Button(
                    onClick = {
                        val slot = selectedSlot ?: return@Button
                        if (!isReschedule && petName.isBlank()) {
                            petNameError = "Please enter your pet's name."
                            return@Button
                        }
                        onSubmit(selectedDate, slot, petName.trim(), remarks)
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    enabled = !isSubmitting && selectedSlot != null && remarks.length <= MAX_REMARKS
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    } else {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = when {
                            isSubmitting -> "Saving..."
                            isReschedule -> "Confirm New Time"
                            else -> "Confirm Booking • RM %.2f".format(service.fee)
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        selectedDate = MalaysiaTime.dateOfUtcMillis(millis)
                        selectedSlot = null
                        onClearError()
                    }
                    showDatePicker = false
                }) { Text("Select") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

/** FR 8.2 - booking confirmation with its reference number */
@Composable
fun BookingConfirmationDialog(appointment: UserServiceAppointment, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text("Booking received") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Reference number", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(appointment.appointmentId, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(4.dp))
                Text("${appointment.serviceName}${if (appointment.providerName.isNotBlank()) " • ${appointment.providerName}" else ""}")
                Text("${appointment.appointmentDate}, ${appointment.formattedTimeRange}")
                Text("Pet: ${appointment.petName}")
                Text("Price: RM %.2f".format(appointment.fee))
                Text("Status: ${appointment.status.label}", fontWeight = FontWeight.SemiBold)
                Text(
                    "The provider will confirm or reject it. If it is not confirmed by the start time, it is cancelled automatically.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("OK") } }
    )
}
