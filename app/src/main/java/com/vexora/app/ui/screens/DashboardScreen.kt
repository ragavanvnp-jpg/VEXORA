package com.vexora.app.ui.screens

import com.vexora.app.R

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Summarize
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vexora.app.core.model.Permission
import com.vexora.app.core.model.RolePermissions
import com.vexora.app.core.model.Session
import com.vexora.app.ui.components.localizedLabel
import com.vexora.app.ui.components.localizedPaymentMethod
import com.vexora.app.ui.components.GradientButton
import com.vexora.app.ui.components.VexoraMark
import com.vexora.app.ui.theme.VexoraColors

enum class DashboardModule { INVENTORY, SALES, PURCHASES, CUSTOMERS, EXPENSES, DAY_CLOSING, STAFF, REPORTS, SETTINGS }

private data class Module(
    val key: DashboardModule,
    val icon: ImageVector, val titleRes: Int, val subtitleRes: Int,
    val permission: Permission, val managePermission: Permission
)

private val modules = listOf(
    Module(DashboardModule.INVENTORY, Icons.Filled.Inventory2, R.string.module_inventory,
        R.string.module_inventory_sub, Permission.VIEW_DASHBOARD, Permission.MANAGE_INVENTORY),
    Module(DashboardModule.SALES, Icons.Filled.PointOfSale, R.string.module_sales,
        R.string.module_sales_sub, Permission.VIEW_SALES, Permission.CREATE_SALES),
    Module(DashboardModule.PURCHASES, Icons.Filled.LocalShipping, R.string.module_purchases,
        R.string.module_purchases_sub, Permission.MANAGE_PURCHASES, Permission.MANAGE_PURCHASES),
    Module(DashboardModule.CUSTOMERS, Icons.Filled.People, R.string.module_customers,
        R.string.module_customers_sub, Permission.VIEW_SALES, Permission.CREATE_SALES),
    Module(DashboardModule.EXPENSES, Icons.Filled.ReceiptLong, R.string.expenses,
        R.string.expenses_subtitle, Permission.MANAGE_PURCHASES, Permission.MANAGE_PURCHASES),
    Module(DashboardModule.DAY_CLOSING, Icons.Filled.Summarize, R.string.day_closing,
        R.string.day_closing_subtitle, Permission.VIEW_REPORTS, Permission.VIEW_REPORTS),
    Module(DashboardModule.STAFF, Icons.Filled.Groups, R.string.module_staff,
        R.string.module_staff_sub, Permission.MANAGE_USERS, Permission.MANAGE_USERS),
    Module(DashboardModule.REPORTS, Icons.Filled.Assessment, R.string.module_reports,
        R.string.module_reports_sub, Permission.VIEW_REPORTS, Permission.VIEW_REPORTS),
    Module(DashboardModule.SETTINGS, Icons.Filled.Settings, R.string.module_settings,
        R.string.module_settings_sub, Permission.VIEW_DASHBOARD, Permission.MANAGE_SETTINGS)
)

/**
 * Foundation dashboard after login/registration. Modules are shown according
 * to the signed-in user's role; business modules plug in here next, always
 * reading/writing under tenants/{tenantId}/...
 */
@Composable
fun DashboardScreen(
    session: Session, onOpenModule: (DashboardModule) -> Unit,
    onSignOut: () -> Unit,
    lowStockCount: Int = 0, expiringCount: Int = 0
) {
    val tenant = session.tenant
    val profile = session.profile

    Column(
        Modifier.fillMaxSize().background(VexoraColors.Background)
            .verticalScroll(rememberScrollState())
    ) {
        Box(
            Modifier.fillMaxWidth().background(VexoraColors.HeroGradient)
                .padding(horizontal = 24.dp, vertical = 30.dp)
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    VexoraMark(width = 84)
                    Spacer(Modifier.size(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            tenant.name, color = Color.White,
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            tenant.businessType.localizedLabel() + "  •  " + listOf(tenant.city, tenant.district, tenant.state, tenant.country).filter { it.isNotBlank() }.joinToString(", "),
                            color = VexoraColors.Silver,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
                Spacer(Modifier.height(20.dp))
                Text(
                    stringResource(R.string.auth_hello, profile.name.ifBlank { stringResource(R.string.dash_admin) }),
                    color = Color.White, style = MaterialTheme.typography.headlineMedium
                )
                Spacer(Modifier.height(8.dp))
                Row {
                    Badge(profile.role.localizedLabel(), VexoraColors.Gold, Color(0xFF3A2C00))
                    Spacer(Modifier.size(8.dp))
                    if (session.isPreview) {
                        Badge(stringResource(R.string.common_preview_mode_caps), VexoraColors.Orange, Color.White)
                    } else {
                        Badge(stringResource(R.string.common_cloud_synced_caps), VexoraColors.SkyBlue, Color.White)
                    }
                }
            }
        }

        Column(Modifier.padding(horizontal = 24.dp, vertical = 22.dp)) {
            if (lowStockCount > 0 || expiringCount > 0) {
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFFFFF3E0)).padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Warning, contentDescription = null,
                                tint = Color(0xFFC62828))
                            Spacer(Modifier.size(8.dp))
                            Text(stringResource(R.string.alerts),
                                style = MaterialTheme.typography.titleMedium,
                                color = VexoraColors.Navy,
                                fontWeight = FontWeight.Bold)
                        }
                        if (lowStockCount > 0) {
                            Text(
                                stringResource(R.string.low_stock_alerts) +
                                    ": " + lowStockCount,
                                color = Color(0xFFC62828),
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (expiringCount > 0) {
                            Text(
                                stringResource(R.string.expiring_alerts) +
                                    ": " + expiringCount,
                                color = Color(0xFFC62828),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
            Text(stringResource(R.string.dash_business_modules), style = MaterialTheme.typography.titleLarge, color = VexoraColors.Navy)
            Spacer(Modifier.height(6.dp))
            Text(
                stringResource(R.string.dash_all_modules_live),
                style = MaterialTheme.typography.bodyMedium, color = VexoraColors.Muted
            )
            Spacer(Modifier.height(14.dp))

            val visible = modules.chunked(2)
            visible.forEach { rowModules ->
                Row(Modifier.fillMaxWidth()) {
                    rowModules.forEachIndexed { index, module ->
                        val allowed = RolePermissions.has(profile.role, module.permission)
                        Box(
                            Modifier.weight(1f).clip(RoundedCornerShape(18.dp))
                                .background(Color.White)
                                .clickable(enabled = allowed) {
                                    onOpenModule(module.key)
                                }
                                .padding(18.dp)
                        ) {
                            Column {
                                Box(
                                    Modifier.size(48.dp).clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (allowed) VexoraColors.PrimaryGradient
                                            else androidx.compose.ui.graphics.Brush.horizontalGradient(
                                                listOf(Color(0xFFDCE7F5), Color(0xFFDCE7F5))
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        module.icon, contentDescription = null,
                                        tint = if (allowed) Color.White else VexoraColors.Muted,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                                Spacer(Modifier.height(12.dp))
                                Text(stringResource(module.titleRes), style = MaterialTheme.typography.titleMedium,
                                    color = VexoraColors.Navy)
                                Text(stringResource(module.subtitleRes), style = MaterialTheme.typography.bodyMedium,
                                    color = VexoraColors.Muted)
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    when {
                                        !allowed -> stringResource(R.string.common_no_access_caps)
                                        RolePermissions.has(profile.role, module.managePermission) ->
                                            stringResource(R.string.common_open_module_caps)
                                        else -> stringResource(R.string.common_view_only_caps)
                                    },
                                    fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp,
                                    color = if (allowed) VexoraColors.ElectricBlue else VexoraColors.Muted
                                )
                            }
                        }
                        if (index == 0 && rowModules.size > 1) Spacer(Modifier.size(14.dp))
                    }
                    if (rowModules.size == 1) Spacer(Modifier.weight(1f))
                }
                Spacer(Modifier.height(14.dp))
            }

            Spacer(Modifier.height(10.dp))
            GradientButton(
                text = stringResource(R.string.settings_sign_out),
                onClick = onSignOut,
                icon = Icons.AutoMirrored.Filled.Logout,
                brush = androidx.compose.ui.graphics.Brush.horizontalGradient(
                    listOf(VexoraColors.Navy, Color(0xFF0A2E63))
                )
            )
            Spacer(Modifier.height(18.dp))
            Text(
                stringResource(R.string.misc_brand_slogan_line),
                fontSize = 12.sp, color = VexoraColors.Muted,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }
}

@Composable
private fun Badge(text: String, background: Color, foreground: Color) {
    Box(
        Modifier.clip(RoundedCornerShape(50)).background(background)
            .padding(horizontal = 12.dp, vertical = 5.dp)
    ) {
        Text(text, color = foreground, fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
    }
}
