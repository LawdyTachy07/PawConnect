package com.example.pawconnect.business.overview.logic

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pawconnect.business.overview.data.BusinessOverviewUiState
import com.example.pawconnect.business.overview.ui.BusinessOverviewUiEvent
import com.example.pawconnect.data.mapper.toBusinessProduct
import com.example.pawconnect.data.mapper.toUserOrder
import com.example.pawconnect.data.remote.UserSession
import com.example.pawconnect.data.repository.AdoptionRepository
import com.example.pawconnect.data.repository.AppointmentRepository
import com.example.pawconnect.data.repository.BusinessRepository
import com.example.pawconnect.data.repository.ComplaintRepository
import com.example.pawconnect.data.repository.OrderRepository
import com.example.pawconnect.data.repository.PetRepository
import com.example.pawconnect.data.repository.ProductRepository
import com.example.pawconnect.data.repository.UserRepository
import com.example.pawconnect.user.order.data.OrderStatus
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class BusinessOverviewViewModel(
    private val businessRepository: BusinessRepository = BusinessRepository(),
    private val productRepository: ProductRepository = ProductRepository(),
    private val orderRepository: OrderRepository = OrderRepository(),
    private val userRepository: UserRepository = UserRepository(),
    private val petRepository: PetRepository = PetRepository(),
    private val adoptionRepository: AdoptionRepository = AdoptionRepository(),
    private val appointmentRepository: AppointmentRepository = AppointmentRepository(),
    private val complaintRepository: ComplaintRepository = ComplaintRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(BusinessOverviewUiState(isLoading = true))
    val uiState: StateFlow<BusinessOverviewUiState> = _uiState.asStateFlow()

    init {
        loadOverview()
    }

    // THE SWITCHBOARD
    fun onEvent(event: BusinessOverviewUiEvent) {
        when (event) {
            is BusinessOverviewUiEvent.OnRefresh -> loadOverview()
            is BusinessOverviewUiEvent.OnDismissError -> _uiState.update { it.copy(errorMessage = null) }
            is BusinessOverviewUiEvent.OnOpenListings,
            is BusinessOverviewUiEvent.OnOpenOrders -> {
                // Navigation is handled by BusinessOverviewRoute
            }
        }
    }

    private fun loadOverview() {
        val businessId = UserSession.businessId
        if (businessId == null) {
            _uiState.update { it.copy(isLoading = false, errorMessage = "Please log in as a business to see the overview.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }

            try {
                // 1. Load everything at the same time (faster than one by one)
                val businessJob = async { businessRepository.fetchBusinessById(businessId) }
                val productsJob = async { productRepository.fetchMyProducts() }
                val ordersJob = async { orderRepository.fetchBusinessOrders() }
                val petsJob = async { petRepository.fetchMyPets() }
                val applicationsJob = async { adoptionRepository.fetchBusinessApplications() }
                val appointmentsJob = async { appointmentRepository.fetchBusinessAppointments() }
                val complaintsJob = async { complaintRepository.fetchBusinessComplaints() }

                val business = businessJob.await()
                val products = productsJob.await().map { it.toBusinessProduct() }
                val orders = ordersJob.await()
                val pets = petsJob.await()
                val applications = applicationsJob.await()
                val appointments = appointmentsJob.await()
                val complaints = complaintsJob.await()

                // 2. Order cards (only this business's items) for sales + recent orders
                val items = orderRepository.fetchOrderItems(orders.mapNotNull { it.orderId })
                val productNames = products.associate { it.id to it.name }
                val customers = userRepository.fetchUsersByIds(orders.map { it.userId }).associateBy { it.userId }
                val orderCards = orders.map { order ->
                    order.toUserOrder(
                        items = items.filter { it.orderId == order.orderId },
                        productNames = productNames,
                        customer = customers[order.userId]
                    )
                }

                // 3. Work out the dashboard numbers
                val thisMonth = SimpleDateFormat("yyyy-MM", Locale.US).format(Date())
                val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

                val salesThisMonth = orders.zip(orderCards)
                    .filter { (dto, card) -> dto.createdAt.orEmpty().startsWith(thisMonth) && card.status != OrderStatus.CANCELLED }
                    .sumOf { (_, card) -> card.subtotal }

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        businessName = business?.businessName.orEmpty(),
                        businessType = business?.businessType.orEmpty(),
                        totalProducts = products.size,
                        lowStockProducts = products.filter { p -> p.isLowStock }.sortedBy { p -> p.stockQuantity },
                        ordersToShip = orderCards.count { card -> card.status == OrderStatus.PROCESSING },
                        salesThisMonth = salesThisMonth,
                        recentOrders = orderCards.take(3),
                        petsAvailable = pets.count { pet -> (pet.adoptionStatus ?: "Available") == "Available" },
                        pendingApplications = applications.count { app -> (app.applicationStatus ?: "Pending") == "Pending" },
                        upcomingBookings = appointments.count { appt ->
                            appt.appointmentDate >= today &&
                                (appt.appointmentStatus ?: "Pending") in listOf("Pending", "Confirmed")
                        },
                        openComplaints = complaints.count { c -> (c.complaintStatus ?: "Pending") in listOf("Pending", "In Review") }
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = e.message ?: "Failed to load the overview.") }
            }
        }
    }
}
