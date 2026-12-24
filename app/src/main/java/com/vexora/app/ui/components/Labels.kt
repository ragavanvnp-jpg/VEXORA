package com.vexora.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.vexora.app.R
import com.vexora.app.core.model.BusinessLogic
import com.vexora.app.core.model.BusinessType
import com.vexora.app.core.model.PrinterConnection
import com.vexora.app.core.model.UserRole

/**
 * Localized display labels (v1.5.0). English enum labels stay untouched for
 * receipts, share text and stored data; screens use these instead.
 */

@Composable
fun BusinessType.localizedLabel(): String = stringResource(
    when (this) {
        BusinessType.RETAIL -> R.string.biz_retail
        BusinessType.WHOLESALE -> R.string.biz_wholesale
        BusinessType.INVENTORY -> R.string.biz_inventory
        BusinessType.RESTAURANT -> R.string.biz_restaurant
        BusinessType.SERVICES -> R.string.biz_services
        BusinessType.MANUFACTURING -> R.string.biz_manufacturing
        BusinessType.PHARMACY -> R.string.biz_pharmacy
        BusinessType.SALON -> R.string.biz_salon
        BusinessType.OTHER -> R.string.biz_other
    }
)

@Composable
fun BusinessType.localizedDescription(): String = stringResource(
    when (this) {
        BusinessType.RETAIL -> R.string.biz_retail_desc
        BusinessType.WHOLESALE -> R.string.biz_wholesale_desc
        BusinessType.INVENTORY -> R.string.biz_inventory_desc
        BusinessType.RESTAURANT -> R.string.biz_restaurant_desc
        BusinessType.SERVICES -> R.string.biz_services_desc
        BusinessType.MANUFACTURING -> R.string.biz_manufacturing_desc
        BusinessType.PHARMACY -> R.string.biz_pharmacy_desc
        BusinessType.SALON -> R.string.biz_salon_desc
        BusinessType.OTHER -> R.string.biz_other_desc
    }
)

@Composable
fun UserRole.localizedLabel(): String = stringResource(
    when (this) {
        UserRole.OWNER_ADMIN -> R.string.role_owner_admin
        UserRole.ADMIN -> R.string.role_admin
        UserRole.MANAGER -> R.string.role_manager
        UserRole.STAFF -> R.string.role_staff
        UserRole.VIEWER -> R.string.role_viewer
    }
)

@Composable
fun BusinessLogic.ReportRange.localizedLabel(): String = stringResource(
    when (this) {
        BusinessLogic.ReportRange.TODAY -> R.string.report_range_today
        BusinessLogic.ReportRange.DAYS_7 -> R.string.report_range_7days
        BusinessLogic.ReportRange.DAYS_30 -> R.string.report_range_30days
        BusinessLogic.ReportRange.THIS_MONTH -> R.string.report_range_month
    }
)

@Composable
fun PrinterConnection.localizedLabel(): String = stringResource(
    when (this) {
        PrinterConnection.NONE -> R.string.printer_connection_none
        PrinterConnection.BLUETOOTH -> R.string.printer_connection_bluetooth
        PrinterConnection.WIFI -> R.string.printer_connection_wifi
    }
)

/** Payment methods are stored in English; only the display is localized. */
@Composable
fun localizedPaymentMethod(method: String): String = when (method) {
    "Cash" -> stringResource(R.string.pay_cash)
    "Card" -> stringResource(R.string.pay_card)
    "UPI" -> stringResource(R.string.pay_upi)
    "Bank" -> stringResource(R.string.pay_bank)
    "Credit" -> stringResource(R.string.pay_credit)
    else -> method
}

private val exactMessageResources: Map<String, Int> = mapOf(
    "Something went wrong. Please try again." to R.string.common_something_wrong,
    "Something went wrong." to R.string.common_something_wrong_short,
    "You do not have permission for this action." to R.string.common_no_permission,
    "Company name is required." to R.string.msg_company_name_required,
    "Enter your company name." to R.string.msg_enter_company_name,
    "Enter the admin name." to R.string.msg_enter_admin_name,
    "Enter a valid admin email." to R.string.msg_valid_admin_email,
    "Enter a valid business email." to R.string.msg_valid_business_email,
    "Enter a valid email address." to R.string.msg_valid_email,
    "Please enter a valid email address." to R.string.msg_valid_email,
    "Enter a valid staff email." to R.string.msg_valid_staff_email,
    "Enter a valid phone number." to R.string.msg_valid_phone,
    "Enter your password." to R.string.msg_enter_password,
    "Passwords do not match." to R.string.msg_passwords_mismatch,
    "Please accept the Terms to continue." to R.string.msg_accept_terms,
    "Select your country." to R.string.msg_select_country,
    "Select your state / province." to R.string.msg_select_state,
    "Select your district." to R.string.msg_select_district,
    "Enter your email above, then tap Forgot password." to R.string.msg_enter_email_forgot,
    "Email or password is incorrect." to R.string.msg_email_password_incorrect,
    "This email is already registered. Please log in." to R.string.msg_email_registered,
    "This account has been disabled." to R.string.msg_account_disabled,
    "This account has been deactivated by your admin." to R.string.msg_account_deactivated,
    "Password is too weak. Use at least 8 characters with letters and numbers." to R.string.msg_password_weak,
    "Network error. Check your connection and try again." to R.string.msg_network_error,
    "Too many attempts. Please wait a few minutes and try again." to R.string.msg_too_many_attempts,
    "Login failed. Please try again." to R.string.msg_login_failed,
    "Account creation failed. Please try again." to R.string.msg_account_creation_failed,
    "Authentication failed. Please try again." to R.string.msg_auth_failed,
    "Google Sign-In failed. Please try again." to R.string.msg_google_failed_retry,
    "Company link is missing for this account." to R.string.msg_company_link_missing,
    "Company not found. Contact your admin." to R.string.msg_company_not_found,
    "Could not load data." to R.string.msg_could_not_load_data,
    "Could not load inventory. Please try again." to R.string.inv_could_not_load,
    "Could not save item." to R.string.inv_could_not_save,
    "Could not delete item." to R.string.inv_could_not_delete,
    "Could not adjust stock." to R.string.inv_could_not_adjust,
    "Item not found." to R.string.inv_item_not_found,
    "This item no longer exists." to R.string.inv_item_gone,
    "Cannot remove more than current stock." to R.string.inv_cannot_remove_more,
    "Enter a quantity above 0." to R.string.inv_enter_qty_above_zero,
    "Customer name is required." to R.string.cust_name_required_msg,
    "Opening balance must be a number of 0 or more." to R.string.cust_opening_balance_msg,
    "Customer not found." to R.string.cust_not_found,
    "Payment recorded." to R.string.cust_payment_recorded,
    "Payment amount must be more than 0." to R.string.cust_payment_amount_msg,
    "Enter an amount more than 0." to R.string.cust_enter_amount,
    "Sale not found." to R.string.sale_not_found,
    "This sale is already void." to R.string.sale_already_void,
    "Only Owner/Admin/Manager can void a sale." to R.string.sale_only_void_roles,
    "Enter a tax rate between 0 and 100." to R.string.tax_rate_range_msg,
    "Company profile saved." to R.string.settings_company_saved,
    "Invite cancelled." to R.string.staff_invite_cancelled,
    "This email is already a member." to R.string.staff_already_member,
    "A pending invite already exists for this email." to R.string.staff_pending_exists,
    "Owner role cannot be invited." to R.string.staff_owner_cannot_invite,
    "You cannot invite a role above your own level." to R.string.staff_cannot_invite_higher,
    "The Owner role cannot be changed or removed." to R.string.staff_owner_no_change,
    "The Owner cannot be deactivated." to R.string.staff_owner_no_deactivate,
    "The Owner cannot be removed." to R.string.staff_owner_no_remove,
    "You cannot deactivate yourself." to R.string.staff_cannot_deactivate_self,
    "You cannot remove yourself." to R.string.staff_cannot_remove_self,
    "Receipt printed." to R.string.sale_receipt_printed,
    "Receipt sent to printer." to R.string.sale_receipt_sent,
    "Test receipt sent to printer." to R.string.printer_test_sent,
    "Bluetooth permission denied. Printing needs it to reach the printer." to R.string.printer_permission_denied,
    "Bluetooth is OFF. Turn it on, pair the printer, then refresh." to R.string.printer_bt_off,
    "This phone does not support Bluetooth." to R.string.printer_no_bt_support,
    "Enter a valid IP, e.g. 192.168.1.50" to R.string.printer_ip_invalid,
    "Port is required (usually 9100)" to R.string.printer_port_required,
    "Port must be 1-65535" to R.string.printer_port_range,
    "Select a supplier for this purchase." to R.string.msg_select_supplier,
    "Add at least one item to the purchase." to R.string.msg_add_purchase_item,
    "Supplier payment recorded." to R.string.msg_supplier_payment_recorded,
    "Only Owner/Admin/Manager can void a purchase." to R.string.msg_only_void_purchase_roles,
    "Select at least one item to return." to R.string.ret_select_item,
    "Return quantity is more than the returnable quantity." to R.string.ret_qty_too_much,
    "Select the exchange item." to R.string.ret_exchange_select,
    "Not enough stock for the exchange item." to R.string.ret_exchange_stock
)

/**
 * ViewModels/repositories return stable English messages; screens display
 * them through here so banners/toasts follow the chosen language.
 * Unknown (dynamic) messages pass through unchanged.
 */
@Composable
fun localizedMessage(message: String?): String? {
    if (message.isNullOrBlank()) return message
    exactMessageResources[message]?.let { return stringResource(it) }
    return when {
        message.startsWith("Password reset email sent to ") ->
            stringResource(
                R.string.msg_password_reset_sent,
                message.removePrefix("Password reset email sent to ").removeSuffix(".")
            )
        message.startsWith("Google Sign-In failed: ") ->
            stringResource(
                R.string.auth_google_failed,
                message.removePrefix("Google Sign-In failed: ")
            )
        message.startsWith("Sale ") && message.endsWith(" voided. Stock restored.") ->
            stringResource(
                R.string.sale_voided_msg,
                message.removePrefix("Sale ").removeSuffix(" voided. Stock restored.")
            )
        message.startsWith("Purchase ") &&
            message.endsWith(" voided. Stock and payable reversed.") ->
            stringResource(R.string.msg_purchase_voided)
        message.startsWith("Return ") && message.endsWith(" saved.") ->
            stringResource(
                R.string.msg_return_saved,
                message.removePrefix("Return ").removeSuffix(" saved.")
            )
        message.endsWith(" deactivated.") ->
            stringResource(R.string.staff_member_deactivated, message.removeSuffix(" deactivated."))
        message.endsWith(" reactivated.") ->
            stringResource(R.string.staff_member_reactivated, message.removeSuffix(" reactivated."))
        message.endsWith(" removed.") ->
            stringResource(R.string.staff_member_removed, message.removeSuffix(" removed."))
        message.contains(" is now ") && message.endsWith(".") -> {
            val name = message.substringBefore(" is now ")
            val role = message.substringAfter(" is now ").removeSuffix(".")
            stringResource(R.string.staff_member_now_role, name, role)
        }
        else -> message
    }
}
