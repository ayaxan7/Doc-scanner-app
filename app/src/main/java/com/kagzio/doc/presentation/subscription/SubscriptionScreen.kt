package com.kagzio.doc.presentation.subscription

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kagzio.doc.MainActivity
import com.kagzio.doc.data.auth.BillingOrder
import com.kagzio.doc.data.auth.BillingPlan
import com.kagzio.doc.presentation.theme.GradientBlueStart
import com.kagzio.doc.presentation.theme.GradientPurpleEnd
import com.kagzio.doc.presentation.theme.PrimaryBlue
import kotlin.math.roundToInt

private val PremiumGradient = Brush.horizontalGradient(listOf(GradientPurpleEnd, GradientBlueStart))
private val White = Color.White

@Composable
fun SubscriptionScreen(
    onBack: () -> Unit,
    selectedNavIndex: Int = 3,
    onNavItemSelected: (Int) -> Unit = {},
    viewModel: SubscriptionViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var selectedPlanId by remember { mutableStateOf("monthly") }
    val selectedPlan =
        state.plans.firstOrNull { it.id == selectedPlanId } ?: state.plans.firstOrNull()

    LaunchedEffect(state.checkoutOrder) {
        val order: BillingOrder = state.checkoutOrder ?: return@LaunchedEffect
        val activity = context as? MainActivity
        if (activity == null) {
            viewModel.paymentFailed("We couldn't open payments right now. Please try again.")
        } else {
            viewModel.checkoutPresented()
            activity.startRazorpayCheckout(
                order,
                viewModel::verifyPayment,
                viewModel::paymentFailed
            )
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PremiumGradient)
                    .statusBarsPadding()
                    .height(58.dp),
                contentAlignment = Alignment.Center
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.align(Alignment.CenterStart)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = White
                    )
                }

                Text(
                    text = "Subscription",
                    color = White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center
                )
            }
        },
//        bottomBar = {
//            Box(Modifier.background(PremiumGradient).padding(horizontal = 10.dp, vertical = 20.dp)) {
//                BottomNavigationBar(selectedNavIndex, onNavItemSelected, Modifier.fillMaxWidth())
//            }
//        },
    ) { padding ->
        Box(Modifier
            .fillMaxSize()
            .background(PremiumGradient)
            .padding(padding)) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    top = 2.dp,
                    end = 16.dp,
                    bottom = 18.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Text(
                        "Upgrade to Premium",
                        color = White,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        "Choose the plan that fits your document workflow",
                        color = White.copy(alpha = .82f),
                        fontSize = 13.sp
                    )
                    Spacer(Modifier.height(8.dp))
                }
                items(
                    selectedPlan?.features.orEmpty().filter { !it.isNullOrBlank() },
                ) { feature ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            Modifier
                                .size(24.dp)
                                .clip(RoundedCornerShape(50))
                                .background(White),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Check,
                                null,
                                tint = PrimaryBlue,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        Spacer(Modifier.width(5.dp))
                        Text(feature, color = White, fontSize = 14.sp)
                    }
                }
                item { Spacer(Modifier.height(2.dp)) }
                items(state.plans, key = { it.id }) { plan ->
                    PlanCard(
                        plan,
                        selected = plan.id == selectedPlan?.id,
                        onClick = { selectedPlanId = plan.id })
                }
                if (state.loading && state.plans.isEmpty()) item {
                    CircularProgressIndicator(
                        color = White,
                        modifier = Modifier.padding(24.dp)
                    )
                }
                if (!state.configured && !state.loading) item {
                    Text(
                        "Payments are unavailable right now. Please try again later.",
                        color = White,
                        fontSize = 13.sp
                    )
                }
                item {
                    Button(
                        onClick = { selectedPlan?.let(viewModel::buy) },
                        enabled = selectedPlan != null && !state.loading && state.configured,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp),
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = White,
                            contentColor = PrimaryBlue
                        ),
                    ) { Text("Start Premium", fontWeight = FontWeight.Medium) }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Secure payment",
                        color = White,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(7.dp))
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "One-time payment for ${selectedPlan?.days ?: 0} days of access. No automatic renewal.",
                            color = White.copy(alpha = .78f),
                            fontSize = 10.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 10.sp
                        )
                    }
                }
                state.message?.let { message ->
                    item {
                        Text(
                            message,
                            color = White,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlanCard(plan: BillingPlan, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .clickable(onClick = onClick)
            .fillMaxWidth()
            .heightIn(min = 80.dp)
            .clip(shape)
            .then(
                if (selected) Modifier.background(White) else Modifier
                    .background(PremiumGradient)
                    .border(1.dp, White, shape)
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                plan.label,
                color = if (selected) PrimaryBlue else White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
            plan.dailyJobs?.let {
                Text(
                    "$it jobs per day",
                    color = if (selected) PrimaryBlue else White,
                    fontSize = 12.sp
                )
            }
            plan.dailyMinutes?.let {
                Text(
                    "$it minutes per day",
                    color = if (selected) PrimaryBlue else White,
                    fontSize = 12.sp
                )
            }
            if (plan.allTools == false) Text(
                "Tools: ${plan.tools.orEmpty().joinToString()}",
                color = if (selected) PrimaryBlue else White,
                fontSize = 12.sp
            )
            if ((plan.billingCycle ?: plan.id) == "monthly") {
                Text(
                    "₹ ${(plan.amount / 100.0 / 4.0).roundToInt()}.00/week",
                    color = if (selected) Color(0xFF64748B) else White.copy(alpha = .72f),
                    fontSize = 12.sp
                )
            } else if ((plan.billingCycle ?: plan.id) == "yearly") {
                Text(
                    "₹ ${(plan.amount / 100.0 / 12.0).roundToInt()}.00/month",
                    color = if (selected) Color(0xFF64748B) else White.copy(alpha = .72f),
                    fontSize = 12.sp
                )
            }
        }
        Text(
            "₹ ${"%.2f".format(plan.amount / 100.0)}",
            color = if (selected) PrimaryBlue else White,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
