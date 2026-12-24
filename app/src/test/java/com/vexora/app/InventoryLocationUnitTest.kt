package com.vexora.app

import com.vexora.app.core.model.InventoryItem
import com.vexora.app.core.model.InventoryLogic
import com.vexora.app.core.model.LocationData
import com.vexora.app.core.model.Permission
import com.vexora.app.core.model.RolePermissions
import com.vexora.app.core.model.UserRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InventoryLocationUnitTest {

    private fun item(
        name: String, category: String = "General", sku: String = "",
        quantity: Double = 0.0, cost: Double = 0.0, alert: Double = 0.0
    ) = InventoryItem(
        id = name, tenantId = "tenant_1", name = name, sku = sku,
        category = category, quantity = quantity, costPrice = cost,
        lowStockAlert = alert
    )

    @Test
    fun lowStockOnlyWhenAlertSetAndAtOrBelow() {
        assertTrue(InventoryLogic.isLowStock(5.0, 5.0))
        assertTrue(InventoryLogic.isLowStock(0.0, 5.0))
        assertFalse(InventoryLogic.isLowStock(6.0, 5.0))
        assertFalse(InventoryLogic.isLowStock(0.0, 0.0))
    }

    @Test
    fun stockValueAndTotals() {
        assertEquals(500.0, InventoryLogic.stockValue(10.0, 50.0), 0.001)
        assertEquals(0.0, InventoryLogic.stockValue(0.0, 50.0), 0.001)
        val items = listOf(
            item("A", quantity = 10.0, cost = 50.0, alert = 20.0),
            item("B", quantity = 2.0, cost = 100.0, alert = 1.0)
        )
        assertEquals(700.0, InventoryLogic.totalStockValue(items), 0.001)
        assertEquals(1, InventoryLogic.lowStockCount(items))
    }

    @Test
    fun filterBySearchAndCategory() {
        val items = listOf(
            item("Oxygen Cylinder", "Gas", sku = "OXY-47"),
            item("Argon Cylinder", "Gas", sku = "ARG-47"),
            item("Welding Rod", "Consumables", sku = "WR-1")
        )
        assertEquals(2, InventoryLogic.filter(items, "cylinder", null).size)
        assertEquals(1, InventoryLogic.filter(items, "oxy", null).size)
        assertEquals(1, InventoryLogic.filter(items, "", "Consumables").size)
        assertEquals(0, InventoryLogic.filter(items, "rod", "Gas").size)
        assertEquals(listOf("Consumables", "Gas"), InventoryLogic.categories(items))
    }

    @Test
    fun formValidation() {
        assertTrue(
            InventoryLogic.validateForm("", "1", "1", "1", "1").containsKey("name")
        )
        assertTrue(
            InventoryLogic.validateForm("A", "-1", "", "", "").containsKey("quantity")
        )
        assertTrue(
            InventoryLogic.validateForm("A", "abc", "", "", "").containsKey("quantity")
        )
        // Blank numbers are allowed (treated as 0).
        assertTrue(InventoryLogic.validateForm("A", "", "", "", "").isEmpty())
        assertTrue(InventoryLogic.validateForm("A", "2.5", "10", "15", "1").isEmpty())
    }

    @Test
    fun adjustmentNeverBelowZero() {
        assertEquals(7.0, InventoryLogic.adjustedQuantity(5.0, 2.0), 0.001)
        assertEquals(0.0, InventoryLogic.adjustedQuantity(5.0, -9.0), 0.001)
        assertNull(InventoryLogic.parseNonNegative("-3"))
        assertEquals(1200.0, InventoryLogic.parseNonNegative("1,200")!!, 0.001)
    }

    @Test
    fun viewerCannotManageInventoryButStaffCan() {
        assertFalse(RolePermissions.has(UserRole.VIEWER, Permission.MANAGE_INVENTORY))
        assertTrue(RolePermissions.has(UserRole.STAFF, Permission.MANAGE_INVENTORY))
        assertTrue(RolePermissions.has(UserRole.MANAGER, Permission.MANAGE_INVENTORY))
    }

    @Test
    fun locationDataCascades() {
        // UAE + India are the popular first entries.
        assertEquals("AE", LocationData.countries[0].code)
        assertEquals("IN", LocationData.countries[1].code)
        assertTrue(LocationData.countries.size > 200)
        // India: 28 states + 8 UTs; UAE: 7 emirates.
        assertEquals(36, LocationData.statesFor("IN").size)
        assertEquals(7, LocationData.statesFor("AE").size)
        assertTrue(LocationData.statesFor("AE").contains("Dubai"))
        // Tamil Nadu districts complete (38) incl. Chennai.
        val tn = LocationData.districtsFor("IN", "Tamil Nadu")
        assertEquals(38, tn.size)
        assertTrue(tn.contains("Chennai"))
        assertTrue(LocationData.districtsFor("IN", "Kerala").contains("Ernakulam"))
        // Unknown country/state falls back to free text (empty list).
        assertTrue(LocationData.statesFor("ZZ").isEmpty())
        assertTrue(LocationData.districtsFor("AE", "Dubai").isEmpty())
        assertTrue(LocationData.isIndia("India"))
        assertFalse(LocationData.isIndia("United Arab Emirates"))
    }
}
