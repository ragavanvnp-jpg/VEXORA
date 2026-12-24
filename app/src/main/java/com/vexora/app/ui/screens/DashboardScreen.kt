package com.vexora.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.vexora.app.ui.components.GradientButton
import com.vexora.app.ui.components.VexoraMark
import com.vexora.app.ui.theme.VexoraColors

private data class Module(val icon: ImageVector, val title: String, val subtitle: String, val permission: Permission)

private val modules = listOf(
    Module(Icons.Filled.Inventory2, "Inventory", "Stock, categories & transfers", Permission.MANAGE_INVENTORY),
    Module(Icons.Filled.PointOfSale, "Sales / POS", "Billing, invoices & receipts", Permission.CREATE_SALES),
    Module(Icons.Filled.People, "Customers", "Customer ledger & dues", Permission.VIEW_SALES),
    Module(Icons.Filled.Groups, "Staff & Roles", "Invite users, set permissions", Permission.MANAGE_USERS),
    Module(Icons.Filled.Assessment, "Reports", "Daily, monthly & profit reports", Permission.VIEW_REPORTS),
    Module(Icons.Filled.Settings, "Settings", "Company profile & preferences", Permission.MANAGE_SETTINGS)
)

/**
 * Foundation dashboard after login/registration. Modules are shown according
 * to the signed-in user's role; business modules plug in here next, always
 * reading/writing under tenants/{tenantId}/...
 */
@Composable
fun DashboardScreen(session: Session, onSignOut: () -> Unit) {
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
                            "${tenant.businessType.label}  •  ${tenant.city.ifBlank { tenant.country }}",
                            color = VexoraColors.Silver,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
                Spacer(Modifier.height(20.dp))
                Text(
                    "Hello, ${profile.name.ifBlank { "Admin" }}",
                    color = Color.White, style = MaterialTheme.typography.headlineMedium
                )
                Spacer(Modifier.height(8.dp))
                Row {
                    Badge(profile.role.label, VexoraColors.Gold, Color(0xFF3A2C00))
                    Spacer(Modifier.size(8.dp))
                    if (session.isPreview) {
                        Badge("PREVIEW MODE", VexoraColors.Orange, Color.White)
                    } else {
                        Badge("CLOUD SYNCED", VexoraColors.SkyBlue, Color.White)
                    }
                }
            }
        }

        Column(Modifier.padding(horizontal = 24.dp, vertical = 22.dp)) {
            // Tenant isolation card
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    .background(Color.White).padding(18.dp)
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Shield, contentDescription = null,
                            tint = VexoraColors.ElectricBlue)
                        Spacer(Modifier.size(10.dp))
                        Text("Your isolated workspace",
                            style = MaterialTheme.typography.titleMedium, color = VexoraColors.Navy)
                    }
                    Spacer(Modifier.height(10.dp))
                    InfoLine("Tenant ID", tenant.id)
                    InfoLine("Admin", "${profile.name}  (${profile.email})")
                    InfoLine("Role", profile.role.label)
                    InfoLine(
                        "Data location",
                        if (session.isPreview) "This device only (preview)"
                        else "Firestore: tenants/${tenant.id}/…"
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (session.isPreview) Icons.Filled.Lock else Icons.Filled.CloudDone,
                            contentDescription = null, tint = VexoraColors.Muted,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.size(8.dp))
                        Text(
                            if (session.isPreview)
                                "Connect Firebase (google-services.json) to enable cloud login, Google Sign-In and multi-device sync."
                            else
                                "All business data is isolated under your Tenant ID and protected by Firestore security rules.",
                            style = MaterialTheme.typography.bodyMedium, color = VexoraColors.Muted
                        )
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
            Text("Business modules", style = MaterialTheme.typography.titleLarge, color = VexoraColors.Navy)
            Spacer(Modifier.height(6.dp))
            Text(
                "Foundation is ready. Modules appear based on your role permissions.",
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
                                .background(Color.White).padding(18.dp)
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
                                Text(module.title, style = MaterialTheme.typography.titleMedium,
                                    color = VexoraColors.Navy)
                                Text(module.subtitle, style = MaterialTheme.typography.bodyMedium,
                                    color = VexoraColors.Muted)
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    if (allowed) "FOUNDATION READY" else "NO ACCESS FOR YOUR ROLE",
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
                text = "Sign Out",
                onClick = onSignOut,
                icon = Icons.AutoMirrored.Filled.Logout,
                brush = androidx.compose.ui.graphics.Brush.horizontalGradient(
                    listOf(VexoraColors.Navy, Color(0xFF0A2E63))
                )
            )
            Spacer(Modifier.height(18.dp))
            Text(
                "VEXORA  •  Your Business. One Smart Platform.",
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

@Composable
private fun InfoLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = VexoraColors.Muted,
            modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = VexoraColors.Ink,
            fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1.6f))
    }
}
