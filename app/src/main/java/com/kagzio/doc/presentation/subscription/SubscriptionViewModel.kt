package com.kagzio.doc.presentation.subscription

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kagzio.doc.data.auth.BillingMeResponse
import com.kagzio.doc.data.auth.BillingOrder
import com.kagzio.doc.data.auth.BillingPlan
import com.kagzio.doc.data.auth.UsageStatusResponse
import com.kagzio.doc.data.billing.BillingRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class SubscriptionUiState(
    val loading: Boolean = true,
    val configured: Boolean = false,
    val plans: List<BillingPlan> = emptyList(),
    val subscription: BillingMeResponse? = null,
    val usage: UsageStatusResponse? = null,
    val checkoutOrder: BillingOrder? = null,
    val message: String? = null,
)

@HiltViewModel
class SubscriptionViewModel @Inject constructor(
    private val billingRepository: BillingRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(SubscriptionUiState())
    val uiState = _uiState.asStateFlow()

    init { refresh() }

    fun refresh() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(loading = true, message = null)
            val plans = billingRepository.getPlans()
            val subscription = billingRepository.getSubscription()
            val usage = billingRepository.getUsage()
            _uiState.value = _uiState.value.copy(
                loading = false,
                configured = plans.getOrNull()?.configured == true,
                plans = plans.getOrNull()?.plans.orEmpty(),
                subscription = subscription.getOrNull(),
                usage = usage.getOrNull(),
                message = plans.exceptionOrNull()?.message ?: subscription.exceptionOrNull()?.message,
            )
        }
    }

    fun buy(plan: BillingPlan) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(loading = true, message = null)
            billingRepository.createOrder(plan.id)
                .onSuccess { _uiState.value = _uiState.value.copy(loading = false, checkoutOrder = it) }
                .onFailure { _uiState.value = _uiState.value.copy(loading = false, message = it.message) }
        }
    }

    fun checkoutPresented() { _uiState.value = _uiState.value.copy(checkoutOrder = null) }

    fun verifyPayment(orderId: String, paymentId: String, signature: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(loading = true, message = null)
            billingRepository.verifyPayment(orderId, paymentId, signature)
                .onSuccess { refresh() }
                .onFailure { _uiState.value = _uiState.value.copy(loading = false, message = it.message) }
        }
    }

    fun paymentFailed(message: String) {
        _uiState.value = _uiState.value.copy(loading = false, message = message)
    }
}
