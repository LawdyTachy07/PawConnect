package com.example.pawconnect.user.service.ui

import androidx.compose.foundation.horizontalScroll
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
import com.example.pawconnect.data.repository.AppointmentRepository
import com.example.pawconnect.user.service.data.UserService
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun BookServiceDialog(
    service: UserService,
    appointmentRepository: AppointmentRepository = remember { AppointmentRepository() },
    onDismissRequest: () -> Unit,
    onBookingConfirmed: (date: String, startTime: String, remarks: String) -> Unit
) {
    val coroutineScope = rememberCoroutineScope()

    val dateFormatter = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()) }
    var selectedDateStr by remember { mutableStateOf(dateFormatter.format(Calendar.getInstance().time)) }
    var showDatePicker by remember { mutableStateOf(false) }

    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = System.currentTimeMillis()
    )

    var selectedTimeSlot by remember { mutableStateOf("10:00") }
    var petName by remember { mutableStateOf("") }
    var petBreed by remember { mutableStateOf("") }
    var specialRemarks by remember { mutableStateOf("") }
    var bookedSlotTimes by remember { mutableStateOf<List<String>>(emptyList()) }
    var isLoadingSlots by remember { mutableStateOf(false) }

    val defaultTimeSlots = listOf("09:00", "10:00", "11:00", "14:00", "15:00", "16:00", "17:00")

    LaunchedEffect(selectedDateStr) {
        isLoadingSlots = true
        coroutineScope.launch {
            try {
                val slots = appointmentRepository.fetchBookedSlots(service.id, selectedDateStr)
                bookedSlotTimes = slots.map { it.startTime }
            } catch (_: Exception) {
                bookedSlotTimes = emptyList()
            } finally {
                isLoadingSlots = false
            }
        }
    }

    Dialog(onDismissRequest = onDismissRequest) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Book Pet Care Service",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    IconButton(onClick = onDismissRequest, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = service.name,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Storefront,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${service.providerName} • RM %.2f".format(service.fee),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                Text("1. Select Appointment Date *", fontSize = 14.sp, fontWeight = FontWeight.Bold)

                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Date: $selectedDateStr",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Text("Change", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }

                if (showDatePicker) {
                    DatePickerDialog(
                        onDismissRequest = { showDatePicker = false },
                        confirmButton = {
                            TextButton(onClick = {
                                datePickerState.selectedDateMillis?.let { millis ->
                                    selectedDateStr = dateFormatter.format(Date(millis))
                                }
                                showDatePicker = false
                            }) {
                                Text("Select")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showDatePicker = false }) {
                                Text("Cancel")
                            }
                        }
                    ) {
                        DatePicker(state = datePickerState)
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("2. Select Time Slot *", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    if (isLoadingSlots) {
                        Spacer(modifier = Modifier.width(8.dp))
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    defaultTimeSlots.forEach { slot ->
                        val isBooked = bookedSlotTimes.contains(slot)
                        FilterChip(
                            selected = (selectedTimeSlot == slot && !isBooked),
                            enabled = !isBooked,
                            onClick = { selectedTimeSlot = slot },
                            label = {
                                Text(
                                    text = if (isBooked) "$slot (Booked)" else slot,
                                    fontSize = 12.sp
                                )
                            },
                            leadingIcon = {
                                Icon(Icons.Default.AccessTime, contentDescription = null, modifier = Modifier.size(14.dp))
                            }
                        )
                    }
                }

                Text("3. Pet Details & Instructions", fontSize = 14.sp, fontWeight = FontWeight.Bold)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = petName,
                        onValueChange = { petName = it },
                        label = { Text("Pet Name") },
                        placeholder = { Text("e.g. Milo") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )

                    OutlinedTextField(
                        value = petBreed,
                        onValueChange = { petBreed = it },
                        label = { Text("Breed / Type") },
                        placeholder = { Text("e.g. Dog") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )
                }

                OutlinedTextField(
                    value = specialRemarks,
                    onValueChange = { specialRemarks = it },
                    label = { Text("Special Requests / Notes (Optional)") },
                    placeholder = { Text("e.g. Sensitive skin, handle gently") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    shape = RoundedCornerShape(12.dp)
                )

                Button(
                    onClick = {
                        val fullRemarks = buildString {
                            if (petName.isNotBlank()) append("Pet: ${petName.trim()}")
                            if (petBreed.isNotBlank()) append(" ($petBreed)")
                            if (specialRemarks.isNotBlank()) {
                                if (isNotEmpty()) append(" | ")
                                append("Notes: ${specialRemarks.trim()}")
                            }
                        }
                        onBookingConfirmed(selectedDateStr, selectedTimeSlot, fullRemarks)
                        onDismissRequest()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    enabled = selectedDateStr.isNotBlank() && selectedTimeSlot.isNotBlank()
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Confirm Booking • RM %.2f".format(service.fee), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
