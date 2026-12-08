package com.example.pawconnect.business.service.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pawconnect.business.service.data.BusinessService
import com.example.pawconnect.business.service.logic.ServiceValidator
import com.example.pawconnect.user.service.data.MalaysiaTime

/** FR 7.1 (publish), FR 7.2 (validation) and FR 7.4 (update) */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditServiceScreen(
    existingService: BusinessService? = null,
    otherServiceNames: List<String> = emptyList(),
    onBackClick: () -> Unit = {},
    isSaving: Boolean = false,
    saveError: String? = null,
    onSaveService: (BusinessService) -> Unit
) {
    val isEditing = existingService != null

    var serviceName by remember(existingService?.id) { mutableStateOf(existingService?.name ?: "") }
    var category by remember(existingService?.id) { mutableStateOf(existingService?.category ?: "Grooming") }
    var description by remember(existingService?.id) { mutableStateOf(existingService?.description ?: "") }
    var feeText by remember(existingService?.id) { mutableStateOf(existingService?.fee?.let { "%.2f".format(it) } ?: "") }
    var durationText by remember(existingService?.id) { mutableStateOf(existingService?.durationMinutes?.toString() ?: "60") }
    var capacityText by remember(existingService?.id) { mutableStateOf(existingService?.capacity?.toString() ?: "1") }
    var availableDays by remember(existingService?.id) {
        mutableStateOf(existingService?.availableDays ?: listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat"))
    }
    var startTime by remember(existingService?.id) { mutableStateOf(existingService?.startTime ?: "09:00") }
    var endTime by remember(existingService?.id) { mutableStateOf(existingService?.endTime ?: "18:00") }

    var categoryExpanded by remember { mutableStateOf(false) }
    var pickingTimeFor by remember { mutableStateOf<String?>(null) } // "start" or "end"

    // Validation state
    var attemptedSave by remember { mutableStateOf(false) }
    var nameError by remember { mutableStateOf<String?>(null) }
    var categoryError by remember { mutableStateOf<String?>(null) }
    var descriptionError by remember { mutableStateOf<String?>(null) }
    var feeError by remember { mutableStateOf<String?>(null) }
    var durationError by remember { mutableStateOf<String?>(null) }
    var capacityError by remember { mutableStateOf<String?>(null) }
    var daysError by remember { mutableStateOf<String?>(null) }
    var timeError by remember { mutableStateOf<String?>(null) }

    fun validateAll(): Boolean {
        nameError = ServiceValidator.validateName(serviceName, otherServiceNames)
        categoryError = ServiceValidator.validateCategory(category)
        descriptionError = ServiceValidator.validateDescription(description)
        feeError = ServiceValidator.validateFee(feeText)
        durationError = ServiceValidator.validateDuration(durationText)
        capacityError = ServiceValidator.validateCapacity(capacityText)
        daysError = ServiceValidator.validateDays(availableDays)
        timeError = ServiceValidator.validateTimeRange(startTime, endTime, durationText)

        return listOf(nameError, categoryError, descriptionError, feeError, durationError, capacityError, daysError, timeError)
            .all { it == null }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (isEditing) "Edit Care Service" else "Publish New Care Service",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(text = "Service Details", fontSize = 20.sp, fontWeight = FontWeight.Bold)

            OutlinedTextField(
                value = serviceName,
                onValueChange = {
                    serviceName = it
                    if (attemptedSave) nameError = ServiceValidator.validateName(it, otherServiceNames)
                },
                label = { Text("Service Name *") },
                placeholder = { Text("e.g. Full Pet Grooming & Bath") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                isError = nameError != null,
                supportingText = { nameError?.let { msg -> Text(msg, color = MaterialTheme.colorScheme.error) } },
                shape = RoundedCornerShape(12.dp)
            )

            ExposedDropdownMenuBox(
                expanded = categoryExpanded,
                onExpandedChange = { categoryExpanded = !categoryExpanded },
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = category,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Care Category *") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryExpanded) },
                    modifier = Modifier.menuAnchor().fillMaxWidth(),
                    isError = categoryError != null,
                    supportingText = { categoryError?.let { msg -> Text(msg, color = MaterialTheme.colorScheme.error) } },
                    shape = RoundedCornerShape(12.dp)
                )
                ExposedDropdownMenu(expanded = categoryExpanded, onDismissRequest = { categoryExpanded = false }) {
                    ServiceValidator.CATEGORIES.forEach { item ->
                        DropdownMenuItem(
                            text = { Text(item) },
                            onClick = {
                                category = item
                                categoryExpanded = false
                                categoryError = null
                            }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = description,
                onValueChange = {
                    description = it
                    if (attemptedSave) descriptionError = ServiceValidator.validateDescription(it)
                },
                label = { Text("Description *") },
                placeholder = { Text("Describe what is included in this care service...") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3,
                isError = descriptionError != null,
                supportingText = {
                    descriptionError?.let { msg -> Text(msg, color = MaterialTheme.colorScheme.error) }
                        ?: Text("${description.trim().length}/${ServiceValidator.MAX_DESC_LENGTH}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                },
                shape = RoundedCornerShape(12.dp)
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = feeText,
                    onValueChange = {
                        feeText = it
                        if (attemptedSave) feeError = ServiceValidator.validateFee(it)
                    },
                    label = { Text("Price (RM) *") },
                    placeholder = { Text("e.g. 85.00") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    isError = feeError != null,
                    supportingText = { feeError?.let { msg -> Text(msg, color = MaterialTheme.colorScheme.error) } },
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = durationText,
                    onValueChange = {
                        durationText = it
                        if (attemptedSave) {
                            durationError = ServiceValidator.validateDuration(it)
                            timeError = ServiceValidator.validateTimeRange(startTime, endTime, it)
                        }
                    },
                    label = { Text("Duration (mins) *") },
                    placeholder = { Text("5 - 480") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    isError = durationError != null,
                    supportingText = { durationError?.let { msg -> Text(msg, color = MaterialTheme.colorScheme.error) } },
                    shape = RoundedCornerShape(12.dp)
                )
            }

            OutlinedTextField(
                value = capacityText,
                onValueChange = {
                    capacityText = it
                    if (attemptedSave) capacityError = ServiceValidator.validateCapacity(it)
                },
                label = { Text("Capacity per time slot *") },
                placeholder = { Text("1 - 20") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                isError = capacityError != null,
                supportingText = {
                    capacityError?.let { msg -> Text(msg, color = MaterialTheme.colorScheme.error) }
                        ?: Text("How many pets you can take at the same time (1 - 20).", color = MaterialTheme.colorScheme.onSurfaceVariant)
                },
                shape = RoundedCornerShape(12.dp)
            )

            Text(text = "Available Days & Operating Hours", fontSize = 18.sp, fontWeight = FontWeight.Bold)

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MalaysiaTime.DAY_CODES.forEach { day ->
                    FilterChip(
                        selected = day in availableDays,
                        onClick = {
                            availableDays = if (day in availableDays) availableDays - day else availableDays + day
                            if (attemptedSave) daysError = ServiceValidator.validateDays(availableDays)
                        },
                        label = { Text(day) }
                    )
                }
            }
            daysError?.let { msg -> Text(msg, color = MaterialTheme.colorScheme.error, fontSize = 13.sp) }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = { pickingTimeFor = "start" },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.AccessTime, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Opens $startTime")
                }
                OutlinedButton(
                    onClick = { pickingTimeFor = "end" },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.AccessTime, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Closes $endTime")
                }
            }
            timeError?.let { msg -> Text(text = msg, color = MaterialTheme.colorScheme.error, fontSize = 13.sp) }

            if (isEditing) {
                Text(
                    text = "Changes to price, duration, days or hours apply to new bookings only. " +
                        "If existing bookings fall outside the new schedule, you will be asked whether to cancel them.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            saveError?.let { msg ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Text(text = msg, modifier = Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onErrorContainer, fontSize = 14.sp)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Button(
                enabled = !isSaving,
                onClick = {
                    attemptedSave = true
                    if (validateAll()) {
                        onSaveService(
                            BusinessService(
                                id = existingService?.id ?: "",
                                name = serviceName.trim(),
                                category = category.trim(),
                                description = description.trim(),
                                durationMinutes = durationText.trim().toInt(),
                                fee = feeText.trim().toDouble(),
                                capacity = capacityText.trim().toInt(),
                                availableDays = MalaysiaTime.DAY_CODES.filter { it in availableDays },
                                startTime = startTime,
                                endTime = endTime,
                                isActive = existingService?.isActive ?: true,
                                imageUrl = existingService?.imageUrl
                            )
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = when {
                        isSaving -> "Saving Service..."
                        isEditing -> "Save Changes"
                        else -> "Publish Service"
                    },
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            OutlinedButton(
                onClick = onBackClick,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Cancel")
            }
        }
    }

    pickingTimeFor?.let { which ->
        val current = if (which == "start") startTime else endTime
        val pickerState = rememberTimePickerState(
            initialHour = current.substring(0, 2).toInt(),
            initialMinute = current.substring(3, 5).toInt(),
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { pickingTimeFor = null },
            title = { Text(if (which == "start") "Opening time" else "Closing time") },
            text = { TimePicker(state = pickerState) },
            confirmButton = {
                TextButton(onClick = {
                    val picked = "%02d:%02d".format(pickerState.hour, pickerState.minute)
                    if (which == "start") startTime = picked else endTime = picked
                    if (attemptedSave) timeError = ServiceValidator.validateTimeRange(
                        if (which == "start") picked else startTime,
                        if (which == "end") picked else endTime,
                        durationText
                    )
                    pickingTimeFor = null
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickingTimeFor = null }) { Text("Cancel") } }
        )
    }
}
