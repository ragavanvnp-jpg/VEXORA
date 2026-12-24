package com.vexora.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Factory
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Warehouse
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.vexora.app.core.model.BusinessType
import com.vexora.app.core.model.RegistrationDraft
import com.vexora.app.core.model.Validators
import com.vexora.app.ui.AppUiState
import com.vexora.app.ui.components.GradientButton
import com.vexora.app.ui.components.MessageBanner
import com.vexora.app.ui.components.VexoraTextField
import com.vexora.app.ui.theme.VexoraColors

private fun businessIcon(type: BusinessType): ImageVector = when (type) {
    BusinessType.RETAIL -> Icons.Filled.Storefront
    BusinessType.WHOLESALE -> Icons.Filled.Inventory2
    BusinessType.INVENTORY -> Icons.Filled.Warehouse
    BusinessType.RESTAURANT -> Icons.Filled.Restaurant
    BusinessType.SERVICES -> Icons.Filled.Handyman
    BusinessType.MANUFACTURING -> Icons.Filled.Factory
    BusinessType.PHARMACY -> Icons.Filled.MedicalServices
    BusinessType.SALON -> Icons.Filled.ContentCut
    BusinessType.OTHER -> Icons.Filled.ShoppingBag
}

/**
 * Company registration in 3 steps:
 * 1) Company details  2) Business type  3) Admin (owner) account.
 * Creates the tenant workspace; the admin becomes OWNER_ADMIN.
 */
@Composable
fun RegisterScreen(
    state: AppUiState,
    onBack: () -> Unit,
    onRegister: (RegistrationDraft) -> Unit
) {
    var step by rememberSaveable { mutableIntStateOf(0) }

    var companyName by rememberSaveable { mutableStateOf("") }
    var businessEmail by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var country by rememberSaveable { mutableStateOf("") }
    var city by rememberSaveable { mutableStateOf("") }
    var businessTypeName by rememberSaveable { mutableStateOf(BusinessType.RETAIL.name) }
    var adminName by rememberSaveable { mutableStateOf("") }
    var adminEmail by rememberSaveable { mutableStateOf("") }
    var adminPassword by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var agreed by rememberSaveable { mutableStateOf(false) }
    var localError by rememberSaveable { mutableStateOf<String?>(null) }

    val titles = listOf(
        "Create your company" to "Step 1 of 3 — Company details",
        "What type of business?" to "Step 2 of 3 — Business type",
        "Create admin account" to "Step 3 of 3 — You will be the Owner / Admin"
    )

    Column(
        Modifier.fillMaxSize().background(VexoraColors.Background)
            .verticalScroll(rememberScrollState())
    ) {
        AuthTopBar(
            title = titles[step].first,
            subtitle = titles[step].second,
            onBack = { if (step > 0) step-- else onBack() }
        )

        Column(Modifier.padding(horizontal = 24.dp, vertical = 22.dp)) {
            // Step indicator
            Row(Modifier.fillMaxWidth()) {
                repeat(3) { index ->
                    Box(
                        Modifier.weight(1f).height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(
                                if (index <= step) VexoraColors.PrimaryGradient
                                else androidx.compose.ui.graphics.Brush.horizontalGradient(
                                    listOf(VexoraColors.Silver, VexoraColors.Silver)
                                )
                            )
                    )
                    if (index < 2) Spacer(Modifier.size(8.dp))
                }
            }
            Spacer(Modifier.height(22.dp))

            MessageBanner(localError ?: state.error, isError = true)
            if (localError != null || state.error != null) Spacer(Modifier.height(16.dp))

            when (step) {
                0 -> {
                    VexoraTextField(companyName, { companyName = it }, "Company name *",
                        icon = Icons.Filled.Business, placeholder = "e.g. ABC Traders")
                    Spacer(Modifier.height(16.dp))
                    VexoraTextField(businessEmail, { businessEmail = it }, "Business email *",
                        icon = Icons.Filled.Email, keyboardType = KeyboardType.Email,
                        placeholder = "info@company.com")
                    Spacer(Modifier.height(16.dp))
                    VexoraTextField(phone, { phone = it }, "Phone / WhatsApp *",
                        icon = Icons.Filled.Phone, keyboardType = KeyboardType.Phone,
                        placeholder = "+971 50 000 0000")
                    Spacer(Modifier.height(16.dp))
                    VexoraTextField(country, { country = it }, "Country *",
                        icon = Icons.Filled.Public, placeholder = "e.g. UAE / India")
                    Spacer(Modifier.height(16.dp))
                    VexoraTextField(city, { city = it }, "City",
                        icon = Icons.Filled.LocationOn, placeholder = "e.g. Dubai")
                    Spacer(Modifier.height(26.dp))
                    GradientButton("Continue", icon = Icons.AutoMirrored.Filled.ArrowForward, onClick = {
                        localError = when {
                            companyName.isBlank() -> "Enter your company name."
                            !Validators.isValidEmail(businessEmail) -> "Enter a valid business email."
                            !Validators.isValidPhone(phone) -> "Enter a valid phone number."
                            country.isBlank() -> "Enter your country."
                            else -> null
                        }
                        if (localError == null) step = 1
                    })
                }

                1 -> {
                    BusinessType.entries.forEach { type ->
                        val selected = businessTypeName == type.name
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 5.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (selected) Color(0xFFE6F0FF) else Color.White)
                                .border(
                                    if (selected) 2.dp else 1.dp,
                                    if (selected) VexoraColors.ElectricBlue else VexoraColors.Silver,
                                    RoundedCornerShape(16.dp)
                                )
                                .clickable { businessTypeName = type.name }
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier.size(46.dp).clip(RoundedCornerShape(13.dp))
                                    .background(
                                        if (selected) VexoraColors.PrimaryGradient
                                        else androidx.compose.ui.graphics.Brush.horizontalGradient(
                                            listOf(Color(0xFFDCE7F5), Color(0xFFDCE7F5))
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    businessIcon(type), contentDescription = null,
                                    tint = if (selected) Color.White else VexoraColors.ElectricBlue,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(Modifier.size(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(type.label, style = MaterialTheme.typography.titleMedium,
                                    color = VexoraColors.Navy)
                                Text(type.description, style = MaterialTheme.typography.bodyMedium,
                                    color = VexoraColors.Muted)
                            }
                            if (selected) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = "Selected",
                                    tint = VexoraColors.ElectricBlue)
                            }
                        }
                    }
                    Spacer(Modifier.height(22.dp))
                    GradientButton("Continue", icon = Icons.AutoMirrored.Filled.ArrowForward, onClick = {
                        localError = null; step = 2
                    })
                }

                else -> {
                    Box(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                            .background(VexoraColors.HeroGradient).padding(18.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Shield, contentDescription = null,
                                tint = VexoraColors.Gold, modifier = Modifier.size(30.dp))
                            Spacer(Modifier.size(14.dp))
                            Column {
                                Text(companyName.ifBlank { "Your company" },
                                    style = MaterialTheme.typography.titleMedium, color = Color.White)
                                Text(
                                    BusinessType.fromName(businessTypeName).label +
                                        "  •  Isolated tenant workspace",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = VexoraColors.Silver
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                    VexoraTextField(adminName, { adminName = it }, "Admin full name *",
                        icon = Icons.Filled.Person, placeholder = "Your name")
                    Spacer(Modifier.height(16.dp))
                    VexoraTextField(adminEmail, { adminEmail = it }, "Admin email (login) *",
                        icon = Icons.Filled.Email, keyboardType = KeyboardType.Email,
                        placeholder = "you@company.com")
                    Spacer(Modifier.height(16.dp))
                    VexoraTextField(adminPassword, { adminPassword = it }, "Password *",
                        icon = Icons.Filled.Lock, keyboardType = KeyboardType.Password,
                        isPassword = true, placeholder = "Min. 8 characters, letters + numbers")
                    Spacer(Modifier.height(16.dp))
                    VexoraTextField(confirmPassword, { confirmPassword = it }, "Confirm password *",
                        icon = Icons.Filled.Lock, keyboardType = KeyboardType.Password,
                        isPassword = true)
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = agreed, onCheckedChange = { agreed = it })
                        Text(
                            "I agree to the Terms of Service and Privacy Policy.",
                            style = MaterialTheme.typography.bodyMedium, color = VexoraColors.Muted
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                    GradientButton(
                        text = if (state.firebaseConfigured) "Create Company & Admin"
                               else "Create Company (Preview Mode)",
                        loading = state.loading,
                        brush = VexoraColors.AccentGradient,
                        onClick = {
                            localError = when {
                                adminName.isBlank() -> "Enter the admin name."
                                !Validators.isValidEmail(adminEmail) -> "Enter a valid admin email."
                                Validators.passwordProblem(adminPassword) != null ->
                                    Validators.passwordProblem(adminPassword)
                                adminPassword != confirmPassword -> "Passwords do not match."
                                !agreed -> "Please accept the Terms to continue."
                                else -> null
                            }
                            if (localError == null) {
                                onRegister(
                                    RegistrationDraft(
                                        companyName = companyName,
                                        businessEmail = businessEmail,
                                        phone = phone,
                                        country = country,
                                        city = city,
                                        businessType = BusinessType.fromName(businessTypeName),
                                        adminName = adminName,
                                        adminEmail = adminEmail,
                                        adminPassword = adminPassword
                                    )
                                )
                            }
                        }
                    )
                    if (!state.firebaseConfigured) {
                        Spacer(Modifier.height(14.dp))
                        Text(
                            "Preview mode: this creates the company locally on this device " +
                                "only. Your password is not stored. Connect Firebase to " +
                                "enable cloud accounts and multi-device sync.",
                            style = MaterialTheme.typography.bodyMedium, color = VexoraColors.Muted
                        )
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
            Text(
                "Your company data stays isolated under its own Tenant ID. " +
                    "Only invited users with a role can access it.",
                style = MaterialTheme.typography.bodyMedium, color = VexoraColors.Muted
            )
        }
    }
}
