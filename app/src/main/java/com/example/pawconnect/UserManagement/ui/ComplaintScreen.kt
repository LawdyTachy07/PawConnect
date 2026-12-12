package com.example.pawconnect.UserManagement.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.pawconnect.UserManagement.logic.ComplaintValidator
import com.example.pawconnect.data.remote.UserSession
import com.example.pawconnect.data.remote.dto.BusinessDto
import com.example.pawconnect.data.remote.dto.ComplaintDto
import com.example.pawconnect.data.repository.ComplaintRepository
import com.example.pawconnect.ui.theme.PawConnectColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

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
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = My Complaints, 1 = Submit New

    // Create form states (User)
    var selectedBusiness by remember { mutableStateOf<BusinessDto?>(null) }
    var businessDropdownExpanded by remember { mutableStateOf(false) }
    var selectedCategory by remember { mutableStateOf(ComplaintValidator.CATEGORIES.first()) }
    var categoryDropdownExpanded by remember { mutableStateOf(false) }
    var description by remember { mutableStateOf("") }
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    var formError by remember { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }
    var receiptTicketId by remember { mutableStateOf<String?>(null) }

    // List feedback states
    var listError by remember { mutableStateOf<String?>(null) }
    var listSuccess by remember { mutableStateOf<String?>(null) }
    var withdrawingId by remember { mutableStateOf<String?>(null) }

    // Camera / Gallery picker states
    var tempCameraUri by remember { mutableStateOf<Uri?>(null) }
    var showPhotoSourceDialog by remember { mutableStateOf(false) }
    var isPickingForEdit by remember { mutableStateOf(false) }

    // Edit & Delete dialog states (User - FR 2.4 & FR 2.6)
    var editingComplaint by remember { mutableStateOf<ComplaintDto?>(null) }
    var editDescription by remember { mutableStateOf("") }
    var editCategory by remember { mutableStateOf("") }
    var editExistingImageUrl by remember { mutableStateOf<String?>(null) }
    var editNewImageUri by remember { mutableStateOf<Uri?>(null) }
    var isSavingEdit by remember { mutableStateOf(false) }
    var editError by remember { mutableStateOf<String?>(null) }
    var deletingComplaint by remember { mutableStateOf<ComplaintDto?>(null) }

    // Full-screen photo preview state
    var fullScreenImageModel by remember { mutableStateOf<Any?>(null) }

    // Business filter state (FR 2.3 & FR 2.5)
    var statusFilter by remember { mutableStateOf("All") }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            if (isPickingForEdit) {
                editNewImageUri = uri
                editError = null
            } else {
                selectedImageUri = uri
                formError = null
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success: Boolean ->
        val captured = tempCameraUri
        if (success && captured != null) {
            if (isPickingForEdit) {
                editNewImageUri = captured
                editError = null
            } else {
                selectedImageUri = captured
                formError = null
            }
        }
    }

    fun openPhotoChooser(forEdit: Boolean) {
        isPickingForEdit = forEdit
        showPhotoSourceDialog = true
    }

    fun launchCamera() {
        try {
            val uri = createTempComplaintPhotoUri(context)
            tempCameraUri = uri
            cameraLauncher.launch(uri)
        } catch (_: Exception) {
            val msg = "Camera is not available on this device. Please choose a photo from Gallery."
            if (isPickingForEdit) editError = msg else formError = msg
        }
    }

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
                    onClick = { selectedTab = 0; listError = null },
                    label = { Text("My Complaints (${complaints.size})") },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1; formError = null; listError = null; listSuccess = null },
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

                    // Evidence Photo Picker (Camera or Gallery)
                    Text(
                        text = "Evidence Photo (Optional)",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = PawConnectColors.TextPrimary
                    )

                    if (selectedImageUri != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(170.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, PawConnectColors.Border, RoundedCornerShape(12.dp))
                                .clickable { fullScreenImageModel = selectedImageUri }
                        ) {
                            AsyncImage(
                                model = selectedImageUri,
                                contentDescription = "Selected Evidence Photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            IconButton(
                                onClick = { selectedImageUri = null },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(8.dp)
                                    .size(30.dp)
                                    .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Remove Photo",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { openPhotoChooser(forEdit = false) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Change Photo", fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = { selectedImageUri = null },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, PawConnectColors.Error),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = PawConnectColors.Error),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Remove", fontSize = 12.sp)
                            }
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = PawConnectColors.SoftBlue.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, PawConnectColors.Border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { openPhotoChooser(forEdit = false) }
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AddAPhoto,
                                    contentDescription = null,
                                    tint = PawConnectColors.PrimaryBlue,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Take Photo or Choose from Gallery",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PawConnectColors.PrimaryBlue
                                    )
                                    Text(
                                        text = "Attach a photo of the damaged item or issue",
                                        fontSize = 11.sp,
                                        color = PawConnectColors.TextSecondary
                                    )
                                }
                            }
                        }
                    }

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
                                formError = null
                                scope.launch {
                                    var uploadedUrl: String? = null
                                    val localUri = selectedImageUri
                                    if (localUri != null) {
                                        val bytes = readCompressedImageBytes(context, localUri)
                                        if (bytes == null) {
                                            isSubmitting = false
                                            formError = "Could not read the selected photo. Please pick another image."
                                            return@launch
                                        }
                                        val uploadRes = complaintRepo.uploadComplaintImage(bytes)
                                        if (uploadRes.isFailure) {
                                            isSubmitting = false
                                            formError = uploadRes.exceptionOrNull()?.message ?: "Photo upload failed."
                                            return@launch
                                        }
                                        uploadedUrl = uploadRes.getOrNull()
                                    }

                                    val dto = ComplaintDto(
                                        userId = uid,
                                        businessId = bizId,
                                        category = selectedCategory,
                                        description = description.trim(),
                                        imageUrl = uploadedUrl,
                                        complaintStatus = "Pending"
                                    )
                                    val result = complaintRepo.submitComplaint(dto)
                                    isSubmitting = false
                                    result.onSuccess { saved ->
                                        receiptTicketId = saved.complaintId ?: "Generated"
                                        description = ""
                                        selectedImageUri = null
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
            listError?.let { err ->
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

            listSuccess?.let { msg ->
                Surface(
                    color = PawConnectColors.SuccessBackground,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = msg,
                        color = PawConnectColors.Success,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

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
                    val isWithdrawingThis = withdrawingId == item.complaintId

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

                            if (!item.imageUrl.isNullOrBlank()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(140.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .border(1.dp, PawConnectColors.Border, RoundedCornerShape(10.dp))
                                        .clickable { fullScreenImageModel = item.imageUrl }
                                ) {
                                    AsyncImage(
                                        model = item.imageUrl,
                                        contentDescription = "Evidence Photo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Surface(
                                        color = Color.Black.copy(alpha = 0.55f),
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(6.dp)
                                    ) {
                                        Text(
                                            text = "Tap to view photo",
                                            color = Color.White,
                                            fontSize = 10.sp,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }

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
                                            editExistingImageUrl = item.imageUrl
                                            editNewImageUri = null
                                            editError = null
                                        },
                                        enabled = !isWithdrawingThis,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Edit", fontSize = 12.sp)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            listError = null
                                            listSuccess = null
                                            deletingComplaint = item
                                        },
                                        enabled = !isWithdrawingThis,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, PawConnectColors.Error),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = PawConnectColors.Error),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = if (isWithdrawingThis) "Withdrawing..." else "Withdraw",
                                            fontSize = 12.sp
                                        )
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
                                                listError = null
                                                listSuccess = null
                                                scope.launch {
                                                    complaintRepo.updateStatus(item.complaintId, nextStatus)
                                                        .onSuccess {
                                                            listSuccess = "Ticket ${item.complaintId} marked as $nextStatus."
                                                            onRefresh()
                                                        }
                                                        .onFailure { e ->
                                                            listError = e.message ?: "Failed to update status."
                                                        }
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

    // Camera or Gallery dialog
    if (showPhotoSourceDialog) {
        AlertDialog(
            onDismissRequest = { showPhotoSourceDialog = false },
            title = { Text("Attach Evidence Photo", fontWeight = FontWeight.Bold) },
            text = { Text("Take a new photo with your camera or select one from your gallery.") },
            confirmButton = {
                TextButton(onClick = {
                    showPhotoSourceDialog = false
                    launchCamera()
                }) {
                    Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Take Photo")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showPhotoSourceDialog = false
                    galleryLauncher.launch("image/*")
                }) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Gallery")
                }
            }
        )
    }

    // Full-screen photo viewer
    if (fullScreenImageModel != null) {
        Dialog(
            onDismissRequest = { fullScreenImageModel = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.92f)),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = fullScreenImageModel,
                    contentDescription = "Full Screen Evidence Photo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth()
                )
                IconButton(
                    onClick = { fullScreenImageModel = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(24.dp)
                        .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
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
        val previewModel: Any? = editNewImageUri ?: editExistingImageUrl
        AlertDialog(
            onDismissRequest = { if (!isSavingEdit) editingComplaint = null },
            title = { Text("Edit Complaint (${target.complaintId})", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editDescription,
                        onValueChange = { if (it.length <= 1000) editDescription = it; editError = null },
                        label = { Text("Updated Details (10–1000 chars)") },
                        minLines = 3
                    )

                    if (previewModel != null) {
                        AsyncImage(
                            model = previewModel,
                            contentDescription = "Evidence Preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(110.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { openPhotoChooser(forEdit = true) }) {
                                Text("Replace Photo", fontSize = 12.sp)
                            }
                            TextButton(onClick = {
                                editNewImageUri = null
                                editExistingImageUrl = null
                            }) {
                                Text("Remove Photo", color = PawConnectColors.Error, fontSize = 12.sp)
                            }
                        }
                    } else {
                        TextButton(onClick = { openPhotoChooser(forEdit = true) }) {
                            Icon(Icons.Default.AddAPhoto, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Attach Evidence Photo", fontSize = 12.sp)
                        }
                    }

                    editError?.let {
                        Text(text = it, color = PawConnectColors.Error, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isSavingEdit,
                    onClick = {
                        val err = ComplaintValidator.validate(target.businessId, editCategory, editDescription)
                        if (err != null) {
                            editError = err
                        } else if (target.complaintId != null) {
                            isSavingEdit = true
                            scope.launch {
                                var finalImageUrl = editExistingImageUrl
                                val newUri = editNewImageUri
                                if (newUri != null) {
                                    val bytes = readCompressedImageBytes(context, newUri)
                                    if (bytes == null) {
                                        isSavingEdit = false
                                        editError = "Could not read the selected photo."
                                        return@launch
                                    }
                                    val uploadRes = complaintRepo.uploadComplaintImage(bytes)
                                    if (uploadRes.isFailure) {
                                        isSavingEdit = false
                                        editError = uploadRes.exceptionOrNull()?.message ?: "Photo upload failed."
                                        return@launch
                                    }
                                    finalImageUrl = uploadRes.getOrNull()
                                }

                                val updateRes = complaintRepo.updateComplaintDetails(
                                    complaintId = target.complaintId,
                                    businessId = target.businessId,
                                    category = editCategory,
                                    description = editDescription.trim(),
                                    imageUrl = finalImageUrl
                                )
                                isSavingEdit = false
                                updateRes.onSuccess {
                                    editingComplaint = null
                                    listSuccess = "Complaint ${target.complaintId} updated."
                                    onRefresh()
                                }.onFailure { e ->
                                    editError = e.message ?: "Failed to update complaint."
                                }
                            }
                        }
                    }
                ) {
                    Text(if (isSavingEdit) "Saving..." else "Save")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isSavingEdit,
                    onClick = { editingComplaint = null }
                ) {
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
                        withdrawingId = id
                        scope.launch {
                            val res = complaintRepo.deleteComplaint(id)
                            withdrawingId = null
                            res.onSuccess {
                                listSuccess = "Complaint $id withdrawn."
                                onRefresh()
                            }.onFailure { e ->
                                listError = e.message ?: "Failed to withdraw complaint."
                            }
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

private fun createTempComplaintPhotoUri(context: Context): Uri {
    val photoDir = File(context.cacheDir, "pet_photos").apply {
        if (!exists()) mkdirs()
    }
    val photoFile = File(photoDir, "complaint_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        photoFile
    )
}

private suspend fun readCompressedImageBytes(context: Context, uri: Uri): ByteArray? =
    withContext(Dispatchers.IO) {
        try {
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext null
            val bitmap = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
                ?: return@withContext rawBytes

            val maxDimension = 1280
            val scale = minOf(
                1f,
                maxDimension.toFloat() / maxOf(bitmap.width, bitmap.height).toFloat()
            )
            val targetBitmap = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * scale).toInt(),
                    (bitmap.height * scale).toInt(),
                    true
                )
            } else {
                bitmap
            }

            ByteArrayOutputStream().use { out ->
                targetBitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
                out.toByteArray()
            }
        } catch (_: Exception) {
            null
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