package com.kagzio.doc.data.auth

import com.google.gson.Gson
import org.junit.Assert.*
import org.junit.Test

class BillingPlanContractTest {
    private val gson = Gson()

    @Test fun mapsCurrentBackendPlan() {
        val plan = gson.fromJson("""{"id":"123","name":"Monthly","price":19900,"durationDays":30,"billingCycle":"monthly"}""", BillingPlan::class.java)
        assertEquals("Monthly", plan.label)
        assertEquals(19900L, plan.amount)
        assertEquals(30, plan.days)
        assertEquals("monthly", plan.billingCycle)
    }

    @Test fun stillMapsLegacyPlans() {
        val plan = gson.fromJson("""{"id":"weekly","label":"Weekly","amount":9900,"days":7}""", BillingPlan::class.java)
        assertEquals("Weekly", plan.label)
        assertEquals(9900L, plan.amount)
        assertEquals(7, plan.days)
    }

    @Test fun sendsPlanIdWithoutLegacySlug() {
        val json = gson.toJsonTree(CreateOrderRequest(planId = "test-id")).asJsonObject
        assertEquals("test-id", json["planId"].asString)
        assertFalse(json.has("plan"))
    }
}
