package com.example.pawconnect.business.service.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pawconnect.business.service.data.BusinessService
import com.example.pawconnect.business.service.logic.ServiceValidator

@OptIn(ExperimentalMaterial3Api::class)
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
    var feeText by remember(existingService?.id) { mutableStateOf(existingService?.fee?.toString() ?: "85.00") }
    var durationText by remember(existingService?.id) { mutableStateOf(existingService?.durationMinutes?.toString() ?: "60") }
    var availableDays by remember(existingService?.id) { mutableStateOf(existingService?.availableDays ?: "Mon,Tue,Wed,Thu,Fri,Sat") }
    var startTime by remember(existingService?.id) { mutableStateOf(existingService?.startTime ?: "09:00") }
    var endTime by remember(existingService?.id) { mutableStateOf(existingService?.endTime ?: "18:00") }

    var categoryExpanded by remember { mutableStateOf(false) }

    // Validation state
    var attemptedSave by remember { mutableStateOf(false) }
    var nameError by remember { mutableStateOf<String?>(null) }
    var categoryError by remember { mutableStateOf<String?>(null) }
    var descriptionError by remember { mutableStateOf<String?>(null) }
    var feeError by remember { mutableStateOf<String?>(null) }
    var durationError by remember { mutableStateOf<String?>(null) }
    var daysError by remember { mutableStateOf<String?>(null) }
    var timeError by remember { mutableStateOf<String?>(null) }

    fun validateAll(): Boolean {
        nameError = ServiceValidator.validateName(serviceName, otherServiceNames)
        categoryError = ServiceValidator.validateCategory(category)
        descriptionError = ServiceValidator.validateDescription(description)
        feeError = ServiceValidator.validateFee(feeText) // Validates positive pricing (> RM 0.00)
        durationError = ServiceValidator.validateDuration(durationText) // Validates positive duration (> 0 mins)
        daysError = ServiceValidator.validateDays(availableDays)
        timeError = ServiceValidator.validateTimeRange(startTime, endTime)

        return listOf(nameError, categoryError, descriptionError, feeError, durationError, daysError, timeError).all { it == null }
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
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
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
            Text(
                text = "Service Details",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )

            // Service Name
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

            // Category Dropdown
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

                ExposedDropdownMenu(
                    expanded = categoryExpanded,
                    onDismissRequest = { categoryExpanded = false }
                ) {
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

            // Description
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
                    descriptionError?.let { msg ->
                        Text(msg, color = MaterialTheme.colorScheme.error)
                    } ?: Text("${description.trim().length}/${ServiceValidator.MAX_DESC_LENGTH}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                },
                shape = RoundedCornerShape(12.dp)
            )

            // Pricing & Duration Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Fee (RM) - Strict Positive Pricing Validation
                OutlinedTextField(
                    value = feeText,
                    onValueChange = {
                        feeText = it
                        if (attemptedSave) feeError = ServiceValidator.validateFee(it)
                    },
                    label = { Text("Fee (RM) *") },
                    placeholder = { Text("e.g. 85.00") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    isError = feeError != null,
                    supportingText = { feeError?.let { msg -> Text(msg, color = MaterialTheme.colorScheme.error) } },
                    shape = RoundedCornerShape(12.dp)
                )

                // Duration (minutes) - Strict Positive Duration Validation
                OutlinedTextField(
                    value = durationText,
                    onValueChange = {
                        durationText = it
                        if (attemptedSave) durationError = ServiceValidator.validateDuration(it)
                    },
                    label = { Text("Duration (mins) *") },
                    placeholder = { Text("e.g. 60") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    isError = durationError != null,
                    supportingText = { durationError?.let { msg -> Text(msg, color = MaterialTheme.colorScheme.error) } },
                    shape = RoundedCornerShape(12.dp)
                )
            }

            Text(
                text = "Provider Schedule & Operating Hours",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )

            // Operating Days
            OutlinedTextField(
                value = availableDays,
                onValueChange = {
                    availableDays = it
                    if (attemptedSave) daysError = ServiceValidator.validateDays(it)
                },
                label = { Text("Operating Days *") },
                placeholder = { Text("e.g. Mon,Tue,Wed,Thu,Fri,Sat") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                isError = daysError != null,
                supportingText = { daysError?.let { msg -> Text(msg, color = MaterialTheme.colorScheme.error) } },
                shape = RoundedCornerShape(12.dp)
            )

            // Operating Hours Range
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = startTime,
                    onValueChange = { startTime = it },
                    label = { Text("Start Time *") },
                    placeholder = { Text("09:00") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )

                OutlinedTextField(
                    value = endTime,
                    onValueChange = { endTime = it },
                    label = { Text("End Time *") },
                    placeholder = { Text("18:00") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
            }

            timeError?.let { msg ->
                Text(text = msg, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
            }

            saveError?.let { msg ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Text(
                        text = msg,
                        modifier = Modifier.padding(12.dp),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        fontSize = 14.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Button(
                enabled = !isSaving,
                onClick = {
                    attemptedSave = true
                    if (validateAll()) {
                        val newService = BusinessService(
                            id = existingService?.id ?: "",
                            name = serviceName.trim(),
                            category = category.trim(),
                            description = description.trim(),
                            durationMinutes = durationText.trim().toInt(),
                            fee = feeText.trim().toDouble(),
                            availableDays = availableDays.trim(),
                            startTime = startTime.trim(),
                            endTime = endTime.trim()
                        )
                        onSaveService(newService)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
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
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Cancel")
            }
        }
    }
}
