package com.vexora.app.ui.screens

import com.vexora.app.R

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
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Map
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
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
import com.vexora.app.core.model.LocationData
import com.vexora.app.core.model.InventoryLogic
import com.vexora.app.core.model.RegistrationDraft
import com.vexora.app.core.model.LanguageLogic
import com.vexora.app.core.model.TaxLogic
import com.vexora.app.core.model.Validators
import com.vexora.app.ui.AppUiState
import com.vexora.app.ui.components.localizedDescription
import com.vexora.app.ui.components.localizedLabel
import com.vexora.app.ui.components.localizedPaymentMethod
import com.vexora.app.data.i18n.LanguageManager
import com.vexora.app.ui.components.GradientButton
import com.vexora.app.ui.components.LanguageSelectField
import com.vexora.app.ui.components.MessageBanner
import com.vexora.app.ui.components.SearchableSelectField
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
    var countryCode by rememberSaveable { mutableStateOf("") }
    var stateName by rememberSaveable { mutableStateOf("") }
    var stateManual by rememberSaveable { mutableStateOf(false) }
    var district by rememberSaveable { mutableStateOf("") }
    var districtManual by rememberSaveable { mutableStateOf(false) }
    var city by rememberSaveable { mutableStateOf("") }
    var hasTaxNumber by rememberSaveable { mutableStateOf(false) }
    var taxId by rememberSaveable { mutableStateOf("") }
    var businessTypeName by rememberSaveable { mutableStateOf(BusinessType.RETAIL.name) }
    var adminName by rememberSaveable { mutableStateOf("") }
    var adminEmail by rememberSaveable { mutableStateOf("") }
    var adminPassword by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var agreed by rememberSaveable { mutableStateOf(false) }
    var localError by rememberSaveable { mutableStateOf<String?>(null) }
    val context = androidx.compose.ui.platform.LocalContext.current
    // App language: user's saved choice wins; otherwise suggested by country.
    var languageCode by rememberSaveable {
        mutableStateOf(
            if (LanguageManager.hasUserChoice(context)) LanguageManager.savedCode(context) else ""
        )
    }
    var languageTouched by rememberSaveable { mutableStateOf(false) }

    val titles = listOf(
        stringResource(R.string.auth_create_company) to stringResource(R.string.auth_step1),
        stringResource(R.string.auth_what_business) to stringResource(R.string.auth_step2),
        stringResource(R.string.auth_create_admin) to stringResource(R.string.auth_step3)
    )

    Column(
        // imePadding: targetSdk 36 edge-to-edge means the keyboard would
        // otherwise cover the focused field (e.g. password on step 3).
        Modifier.fillMaxSize().background(VexoraColors.Background)
            .imePadding()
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
                    VexoraTextField(companyName, { companyName = it }, stringResource(R.string.auth_company_name_required),
                        icon = Icons.Filled.Business, placeholder = stringResource(R.string.auth_company_name_hint))
                    Spacer(Modifier.height(16.dp))
                    VexoraTextField(businessEmail, { businessEmail = it }, stringResource(R.string.auth_business_email_required),
                        icon = Icons.Filled.Email, keyboardType = KeyboardType.Email,
                        placeholder = stringResource(R.string.auth_company_email_hint))
                    Spacer(Modifier.height(16.dp))
                    VexoraTextField(phone, { phone = it }, stringResource(R.string.common_phone_whatsapp_required),
                        icon = Icons.Filled.Phone, keyboardType = KeyboardType.Phone,
                        placeholder = stringResource(R.string.auth_phone_hint))
                    Spacer(Modifier.height(16.dp))
                    // Cascading location: Country -> State -> District (+ City).
                    SearchableSelectField(
                        value = LocationData.countryByName(country)?.label ?: country,
                        label = stringResource(R.string.common_country_required),
                        options = LocationData.countries.map { it.label },
                        onSelect = { label ->
                            val picked = LocationData.countries.firstOrNull { it.label == label }
                            if (picked != null && picked.name != country) {
                                country = picked.name
                                countryCode = picked.code
                                if (!languageTouched) {
                                    languageCode = LanguageLogic.suggestedLanguageCode(picked.name)
                                }
                                stateName = ""; stateManual = false
                                district = ""; districtManual = false
                            }
                        },
                        icon = Icons.Filled.Public,
                        placeholder = stringResource(R.string.loc_select_country)
                    )
                    Spacer(Modifier.height(16.dp))
                    LanguageSelectField(
                        selectedCode = languageCode,
                        onSelect = { code -> languageCode = code; languageTouched = true }
                    )
                    Spacer(Modifier.height(16.dp))
                    val stateOptions = LocationData.statesFor(countryCode)
                    if (country.isNotBlank() && stateOptions.isNotEmpty() && !stateManual) {
                        SearchableSelectField(
                            value = stateName,
                            label = stringResource(R.string.common_state_province_required),
                            options = stateOptions,
                            onSelect = { picked ->
                                if (picked != stateName) {
                                    stateName = picked
                                    district = ""; districtManual = false
                                }
                            },
                            icon = Icons.Filled.Map,
                            placeholder = stringResource(R.string.loc_select_state),
                            onManualEntry = { stateManual = true; stateName = "" }
                        )
                    } else {
                        VexoraTextField(stateName, { stateName = it }, stringResource(R.string.common_state_province_required),
                            icon = Icons.Filled.Map,
                            placeholder = if (country.isBlank()) stringResource(R.string.loc_select_country_first)
                                else stringResource(R.string.loc_type_state))
                    }
                    Spacer(Modifier.height(16.dp))
                    val districtOptions = LocationData.districtsFor(countryCode, stateName)
                    val districtRequired = LocationData.isIndia(country)
                    if (districtOptions.isNotEmpty() && !districtManual) {
                        SearchableSelectField(
                            value = district,
                            label = if (districtRequired) stringResource(R.string.common_district_required) else stringResource(R.string.common_district),
                            options = districtOptions,
                            onSelect = { district = it },
                            icon = Icons.Filled.LocationCity,
                            placeholder = stringResource(R.string.loc_select_district),
                            onManualEntry = { districtManual = true; district = "" }
                        )
                    } else {
                        VexoraTextField(
                            district, { district = it },
                            if (districtRequired) stringResource(R.string.common_district_required) else stringResource(R.string.common_district),
                            icon = Icons.Filled.LocationCity,
                            placeholder = stringResource(R.string.loc_type_district)
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    VexoraTextField(city, { city = it }, stringResource(R.string.common_city),
                        icon = Icons.Filled.LocationOn, placeholder = stringResource(R.string.auth_city_hint))
                    Spacer(Modifier.height(16.dp))
                    Box(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                            .background(Color.White)
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    if (country.isNotBlank())
                                        stringResource(R.string.tax_have_number_label, TaxLogic.taxIdLabel(country))
                                    else stringResource(R.string.tax_have_number),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = VexoraColors.Navy
                                )
                                Text(
                                    if (hasTaxNumber && country.isNotBlank())
                                        stringResource(
                                            R.string.tax_will_be_default,
                                            TaxLogic.rateLabel(country, TaxLogic.defaultRate(country))
                                        ) + " " + stringResource(R.string.tax_standard_suggestion_short)
                                    else
                                        stringResource(R.string.tax_off_note),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = VexoraColors.Muted
                                )
                            }
                            Switch(
                                checked = hasTaxNumber,
                                onCheckedChange = { hasTaxNumber = it }
                            )
                        }
                    }
                    if (hasTaxNumber) {
                        Spacer(Modifier.height(16.dp))
                        VexoraTextField(
                            taxId, { taxId = it },
                            stringResource(R.string.tax_id_optional, TaxLogic.taxIdLabel(country)),
                            icon = Icons.Filled.Shield,
                            placeholder = stringResource(R.string.tax_registration_number)
                        )
                    }
                    Spacer(Modifier.height(26.dp))
                    GradientButton(stringResource(R.string.common_continue), icon = Icons.AutoMirrored.Filled.ArrowForward, onClick = {
                        localError = when {
                            companyName.isBlank() -> "Enter your company name."
                            !Validators.isValidEmail(businessEmail) -> "Enter a valid business email."
                            !Validators.isValidPhone(phone) -> "Enter a valid phone number."
                            country.isBlank() -> "Select your country."
                            stateName.isBlank() -> "Select your state / province."
                            LocationData.isIndia(country) && district.isBlank() ->
                                "Select your district."
                            else -> null
                        }
                        if (localError == null) {
                            step = 1
                            // Apply chosen/suggested language for the rest of setup.
                            if (languageCode != LanguageManager.savedCode(context)) {
                                LanguageManager.save(context, languageCode)
                                (context as? android.app.Activity)?.recreate()
                            }
                        }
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
                                Text(type.localizedLabel(), style = MaterialTheme.typography.titleMedium,
                                    color = VexoraColors.Navy)
                                Text(type.localizedDescription(), style = MaterialTheme.typography.bodyMedium,
                                    color = VexoraColors.Muted)
                            }
                            if (selected) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = stringResource(R.string.common_selected),
                                    tint = VexoraColors.ElectricBlue)
                            }
                        }
                    }
                    Spacer(Modifier.height(22.dp))
                    GradientButton(stringResource(R.string.common_continue), icon = Icons.AutoMirrored.Filled.ArrowForward, onClick = {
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
                                Text(companyName.ifBlank { stringResource(R.string.auth_your_company) },
                                    style = MaterialTheme.typography.titleMedium, color = Color.White)
                                Text(
                                    BusinessType.fromName(businessTypeName).localizedLabel() +
                                        stringResource(R.string.common_isolated_workspace_suffix),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = VexoraColors.Silver
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                    VexoraTextField(adminName, { adminName = it }, stringResource(R.string.auth_admin_name_required),
                        icon = Icons.Filled.Person, placeholder = stringResource(R.string.cust_your_name))
                    Spacer(Modifier.height(16.dp))
                    VexoraTextField(adminEmail, { adminEmail = it }, stringResource(R.string.auth_admin_email_required),
                        icon = Icons.Filled.Email, keyboardType = KeyboardType.Email,
                        placeholder = stringResource(R.string.auth_email_hint))
                    Spacer(Modifier.height(16.dp))
                    VexoraTextField(adminPassword, { adminPassword = it }, stringResource(R.string.common_password_required),
                        icon = Icons.Filled.Lock, keyboardType = KeyboardType.Password,
                        isPassword = true, placeholder = stringResource(R.string.auth_password_hint))
                    Spacer(Modifier.height(16.dp))
                    VexoraTextField(confirmPassword, { confirmPassword = it }, stringResource(R.string.auth_confirm_password_required),
                        icon = Icons.Filled.Lock, keyboardType = KeyboardType.Password,
                        isPassword = true)
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = agreed, onCheckedChange = { agreed = it })
                        Text(
                            stringResource(R.string.auth_agree_terms),
                            style = MaterialTheme.typography.bodyMedium, color = VexoraColors.Muted
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                    GradientButton(
                        text = if (state.firebaseConfigured) stringResource(R.string.auth_create_company_admin)
                               else stringResource(R.string.auth_create_company_preview),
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
                                        state = stateName,
                                        district = district,
                                        city = city,
                                        businessType = BusinessType.fromName(businessTypeName),
                                        adminName = adminName,
                                        adminEmail = adminEmail,
                                        adminPassword = adminPassword,
                                        hasTaxNumber = hasTaxNumber,
                                        taxId = if (hasTaxNumber) taxId else ""
                                    )
                                )
                            }
                        }
                    )
                    if (!state.firebaseConfigured) {
                        Spacer(Modifier.height(14.dp))
                        Text(
                            stringResource(R.string.auth_preview_note),
                            style = MaterialTheme.typography.bodyMedium, color = VexoraColors.Muted
                        )
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
            Text(
                stringResource(R.string.dash_isolation_note_preview) + " " +
                    stringResource(R.string.auth_only_invited),
                style = MaterialTheme.typography.bodyMedium, color = VexoraColors.Muted
            )
        }
    }
}
