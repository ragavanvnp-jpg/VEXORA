package com.vexora.app

import com.vexora.app.core.model.BusinessType
import com.vexora.app.core.model.Permission
import com.vexora.app.core.model.RolePermissions
import com.vexora.app.core.model.UserRole
import com.vexora.app.core.model.Validators
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VexoraUnitTest {

    @Test
    fun ownerHasAllPermissions() {
        Permission.entries.forEach { permission ->
            assertTrue(RolePermissions.has(UserRole.OWNER_ADMIN, permission))
        }
    }

    @Test
    fun viewerCannotWrite() {
        assertFalse(RolePermissions.has(UserRole.VIEWER, Permission.CREATE_SALES))
        assertFalse(RolePermissions.has(UserRole.VIEWER, Permission.MANAGE_USERS))
        assertTrue(RolePermissions.has(UserRole.VIEWER, Permission.VIEW_DASHBOARD))
    }

    @Test
    fun adminCannotManageCompanyButCanManageUsers() {
        assertFalse(RolePermissions.has(UserRole.ADMIN, Permission.MANAGE_COMPANY))
        assertTrue(RolePermissions.has(UserRole.ADMIN, Permission.MANAGE_USERS))
    }

    @Test
    fun roleGrantingNeverExceedsActorLevel() {
        assertTrue(RolePermissions.canGrant(UserRole.OWNER_ADMIN, UserRole.ADMIN))
        assertFalse(RolePermissions.canGrant(UserRole.ADMIN, UserRole.OWNER_ADMIN))
        assertFalse(RolePermissions.canGrant(UserRole.STAFF, UserRole.VIEWER))
    }

    @Test
    fun validatorsWork() {
        assertTrue(Validators.isValidEmail("owner@company.com"))
        assertFalse(Validators.isValidEmail("owner@company"))
        assertNull(Validators.passwordProblem("vexora123"))
        assertTrue(Validators.passwordProblem("short1") != null)
        assertTrue(Validators.isValidPhone("+971 50 123 4567"))
        assertFalse(Validators.isValidPhone("123"))
    }

    @Test
    fun businessTypeFallbackIsOther() {
        assertEquals(BusinessType.RETAIL, BusinessType.fromName("RETAIL"))
        assertEquals(BusinessType.OTHER, BusinessType.fromName("UNKNOWN"))
        assertEquals(BusinessType.OTHER, BusinessType.fromName(null))
    }
}
