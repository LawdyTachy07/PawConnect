package com.example.pawconnect.UserManagement.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pawconnect.UserManagement.logic.ComplaintValidator
import com.example.pawconnect.data.remote.UserSession
import com.example.pawconnect.data.remote.dto.BusinessDto
import com.example.pawconnect.data.remote.dto.ComplaintDto
import com.example.pawconnect.data.repository.ComplaintRepository
import com.example.pawconnect.ui.theme.PawConnectColors
import kotlinx.coroutines.launch

@Composable
fun ComplaintScreen(
    isBusiness: Boolean,
    complaints: List<ComplaintDto>,
    businesses: List<BusinessDto>,
    isLoading: Boolean,
    complaintRepo: ComplaintRepository,
    onRefresh: () -> Unit,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = My Complaints, 1 = Submit New

    // Create form states (User)
    var selectedBusiness by remember { mutableStateOf<BusinessDto?>(null) }
    var businessDropdownExpanded by remember { mutableStateOf(false) }
    var selectedCategory by remember { mutableStateOf(ComplaintValidator.CATEGORIES.first()) }
    var categoryDropdownExpanded by remember { mutableStateOf(false) }
    var description by remember { mutableStateOf("") }
    var imageUrlInput by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }
    var receiptTicketId by remember { mutableStateOf<String?>(null) }

    // Edit & Delete dialog states (User - FR 2.4 & FR 2.6)
    var editingComplaint by remember { mutableStateOf<ComplaintDto?>(null) }
    var editDescription by remember { mutableStateOf("") }
    var editCategory by remember { mutableStateOf("") }
    var editError by remember { mutableStateOf<String?>(null) }
    var deletingComplaint by remember { mutableStateOf<ComplaintDto?>(null) }

    // Business filter state (FR 2.3 & FR 2.5)
    var statusFilter by remember { mutableStateOf("All") }

    val businessNameMap = remember(businesses) {
        businesses.associate { (it.businessId ?: "") to it.businessName }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PawConnectColors.Background)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = PawConnectColors.HeaderBlue
                )
            }
            Text(
                text = if (isBusiness) "Customer Complaints" else "Reports & Complaints",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = PawConnectColors.HeaderBlue
            )
        }

        val pendingCount = complaints.count { (it.complaintStatus ?: "Pending") == "Pending" }
        val inReviewCount = complaints.count { it.complaintStatus == "In Review" }
        val resolvedCount = complaints.count { it.complaintStatus == "Resolved" }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ComplaintStatChip("Pending", pendingCount, Color(0xFFFFF4E5), Color(0xFFB25E09), Modifier.weight(1f))
            ComplaintStatChip("In Review", inReviewCount, PawConnectColors.SoftBlue, PawConnectColors.PrimaryBlue, Modifier.weight(1f))
            ComplaintStatChip("Resolved", resolvedCount, PawConnectColors.SuccessBackground, PawConnectColors.Success, Modifier.weight(1f))
        }

        if (!isBusiness) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    label = { Text("My Complaints (${complaints.size})") },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1; formError = null },
                    label = { Text("+ New Complaint") },
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("All", "Pending", "In Review", "Resolved").forEach { st ->
                    FilterChip(
                        selected = statusFilter == st,
                        onClick = { statusFilter = st },
                        label = { Text(st, fontSize = 11.sp) }
                    )
                }
            }
        }

        if (!isBusiness && selectedTab == 1) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = PawConnectColors.White),
                border = BorderStroke(1.dp, PawConnectColors.Border)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Submit a Formal Complaint",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = PawConnectColors.TextPrimary
                    )

                    Box {
                        OutlinedButton(
                            onClick = { businessDropdownExpanded = true },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, PawConnectColors.Border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                        ) {
                            Text(
                                text = selectedBusiness?.let { "${it.businessName} (${it.businessId})" }
                                    ?: "Select Target Business / Shelter *",
                                color = if (selectedBusiness == null) PawConnectColors.TextSecondary else PawConnectColors.TextPrimary,
                                fontSize = 14.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                        }
                        DropdownMenu(
                            expanded = businessDropdownExpanded,
                            onDismissRequest = { businessDropdownExpanded = false }
                        ) {
                            businesses.forEach { biz ->
                                DropdownMenuItem(
                                    text = { Text("${biz.businessName} (${biz.businessType})") },
                                    onClick = {
                                        selectedBusiness = biz
                                        businessDropdownExpanded = false
                                        formError = null
                                    }
                                )
                            }
                        }
                    }

                    Box {
                        OutlinedButton(
                            onClick = { categoryDropdownExpanded = true },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, PawConnectColors.Border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                        ) {
                            Text(
                                text = "Category: $selectedCategory",
                                color = PawConnectColors.TextPrimary,
                                fontSize = 14.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                        }
                        DropdownMenu(
                            expanded = categoryDropdownExpanded,
                            onDismissRequest = { categoryDropdownExpanded = false }
                        ) {
                            ComplaintValidator.CATEGORIES.forEach { cat ->
                                DropdownMenuItem(
                                    text = { Text(cat) },
                                    onClick = {
                                        selectedCategory = cat
                                        categoryDropdownExpanded = false
                                        formError = null
                                    }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = description,
                        onValueChange = {
                            if (it.length <= 1000) {
                                description = it
                                formError = null
                            }
                        },
                        label = { Text("Complaint Details (10–1000 characters) *") },
                        minLines = 4,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "${description.trim().length} / 1000 characters",
                        fontSize = 11.sp,
                        color = if (description.trim().length < 10) PawConnectColors.TextSecondary else PawConnectColors.Success,
                        modifier = Modifier.align(Alignment.End)
                    )

                    OutlinedTextField(
                        value = imageUrlInput,
                        onValueChange = { imageUrlInput = it },
                        label = { Text("Evidence Image URL (Optional)") },
                        placeholder = { Text("https://...") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    formError?.let { err ->
                        Surface(
                            color = PawConnectColors.ErrorBackground,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = err,
                                color = PawConnectColors.Error,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Button(
                        onClick = {
                            val uid = UserSession.userId
                            val bizId = selectedBusiness?.businessId.orEmpty()
                            val validationError = ComplaintValidator.validate(bizId, selectedCategory, description)
                            if (uid == null) {
                                formError = "User session not found. Please log in again."
                            } else if (validationError != null) {
                                formError = validationError
                            } else {
                                isSubmitting = true
                                scope.launch {
                                    val dto = ComplaintDto(
                                        userId = uid,
                                        businessId = bizId,
                                        category = selectedCategory,
                                        description = description.trim(),
                                        imageUrl = imageUrlInput.trim().ifBlank { null },
                                        complaintStatus = "Pending"
                                    )
                                    val result = complaintRepo.submitComplaint(dto)
                                    isSubmitting = false
                                    result.onSuccess { saved ->
                                        receiptTicketId = saved.complaintId ?: "Generated"
                                        description = ""
                                        imageUrlInput = ""
                                        selectedBusiness = null
                                        onRefresh()
                                    }.onFailure { e ->
                                        formError = e.message ?: "Submission failed."
                                    }
                                }
                            }
                        },
                        enabled = !isSubmitting,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PawConnectColors.ButtonBlue),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                    ) {
                        Text(
                            text = if (isSubmitting) "Submitting..." else "Submit Complaint",
                            fontWeight = FontWeight.Bold,
                            color = PawConnectColors.White
                        )
                    }
                }
            }
        } else {
            val displayedComplaints = if (isBusiness && statusFilter != "All") {
                complaints.filter { (it.complaintStatus ?: "Pending") == statusFilter }
            } else {
                complaints
            }

            if (isLoading) {
                Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = PawConnectColors.PrimaryBlue)
                }
            } else if (displayedComplaints.isEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = PawConnectColors.White),
                    border = BorderStroke(1.dp, PawConnectColors.Border)
                ) {
                    Text(
                        text = "No complaint records found.",
                        color = PawConnectColors.TextSecondary,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            } else {
                displayedComplaints.forEach { item ->
                    val status = item.complaintStatus ?: "Pending"
                    val ticketId = item.complaintId ?: "C----"
                    val targetName = businessNameMap[item.businessId] ?: item.businessId

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = PawConnectColors.White),
                        border = BorderStroke(1.dp, PawConnectColors.Border)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "$ticketId • ${item.category}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = PawConnectColors.HeaderBlue
                                )
                                ComplaintTicketBadge(status)
                            }

                            Text(
                                text = if (isBusiness) "From User: ${item.userId}" else "Target: $targetName",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = PawConnectColors.TextSecondary
                            )

                            Text(
                                text = item.description,
                                fontSize = 13.sp,
                                color = PawConnectColors.TextPrimary
                            )

                            item.createdAt?.let {
                                Text(
                                    text = "Submitted: ${it.take(19).replace("T", " ")}",
                                    fontSize = 11.sp,
                                    color = PawConnectColors.TextSecondary
                                )
                            }

                            if (!isBusiness && status == "Pending" && item.complaintId != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            editingComplaint = item
                                            editDescription = item.description
                                            editCategory = item.category
                                            editError = null
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Edit", fontSize = 12.sp)
                                    }
                                    OutlinedButton(
                                        onClick = { deletingComplaint = item },
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, PawConnectColors.Error),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = PawConnectColors.Error),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Withdraw", fontSize = 12.sp)
                                    }
                                }
                            }

                            if (isBusiness && item.complaintId != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf("In Review", "Resolved", "Dismissed").forEach { nextStatus ->
                                        OutlinedButton(
                                            onClick = {
                                                scope.launch {
                                                    complaintRepo.updateStatus(item.complaintId, nextStatus)
                                                    onRefresh()
                                                }
                                            },
                                            enabled = status != nextStatus,
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(nextStatus, fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    receiptTicketId?.let { ticketId ->
        AlertDialog(
            onDismissRequest = {
                receiptTicketId = null
                selectedTab = 0
            },
            title = { Text("Complaint Submitted", fontWeight = FontWeight.Bold) },
            text = {
                Text("Your complaint has been recorded with Ticket ID: $ticketId.\nCurrent Status: Pending.")
            },
            confirmButton = {
                TextButton(onClick = {
                    receiptTicketId = null
                    selectedTab = 0
                }) {
                    Text("View My Complaints")
                }
            }
        )
    }

    editingComplaint?.let { target ->
        AlertDialog(
            onDismissRequest = { editingComplaint = null },
            title = { Text("Edit Complaint (${target.complaintId})", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editDescription,
                        onValueChange = { if (it.length <= 1000) editDescription = it; editError = null },
                        label = { Text("Updated Details (10–1000 chars)") },
                        minLines = 3
                    )
                    editError?.let {
                        Text(text = it, color = PawConnectColors.Error, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val err = ComplaintValidator.validate(target.businessId, editCategory, editDescription)
                    if (err != null) {
                        editError = err
                    } else if (target.complaintId != null) {
                        scope.launch {
                            complaintRepo.updateComplaintDetails(
                                complaintId = target.complaintId,
                                businessId = target.businessId,
                                category = editCategory,
                                description = editDescription.trim(),
                                imageUrl = target.imageUrl
                            )
                            editingComplaint = null
                            onRefresh()
                        }
                    }
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingComplaint = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    deletingComplaint?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingComplaint = null },
            title = { Text("Withdraw Complaint?", fontWeight = FontWeight.Bold) },
            text = {
                Text("Are you sure you want to withdraw ticket ${target.complaintId}? This action cannot be undone.")
            },
            confirmButton = {
                TextButton(onClick = {
                    val id = target.complaintId
                    deletingComplaint = null
                    if (id != null) {
                        scope.launch {
                            complaintRepo.deleteComplaint(id)
                            onRefresh()
                        }
                    }
                }) {
                    Text("Withdraw", color = PawConnectColors.Error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingComplaint = null }) {
                    Text("Keep")
                }
            }
        )
    }
}

@Composable
private fun ComplaintStatChip(
    label: String,
    count: Int,
    bgColor: Color,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = count.toString(), fontWeight = FontWeight.Bold, fontSize = 16.sp, color = textColor)
            Text(text = label, fontSize = 11.sp, color = textColor)
        }
    }
}

@Composable
private fun ComplaintTicketBadge(status: String) {
    val (bg, fg) = when (status) {
        "Pending" -> Color(0xFFFFF4E5) to Color(0xFFB25E09)
        "In Review" -> PawConnectColors.SoftBlue to PawConnectColors.PrimaryBlue
        "Resolved" -> PawConnectColors.SuccessBackground to PawConnectColors.Success
        else -> Color(0xFFEEEEEE) to PawConnectColors.TextSecondary
    }
    Surface(shape = RoundedCornerShape(8.dp), color = bg) {
        Text(
            text = status,
            color = fg,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}