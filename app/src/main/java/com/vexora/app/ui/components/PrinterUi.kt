package com.vexora.app.ui.components

import com.vexora.app.R

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.vexora.app.core.model.PaperWidth
import com.vexora.app.core.model.PrinterConnection
import com.vexora.app.core.model.PrinterLogic
import com.vexora.app.core.model.PrinterSettings
import com.vexora.app.core.model.Session
import com.vexora.app.data.print.PrinterPrefs
import com.vexora.app.data.print.ReceiptPrinter
import com.vexora.app.ui.theme.VexoraColors
import kotlinx.coroutines.launch

/**
 * Settings > Printer: Bluetooth (paired ESC/POS thermal) or Wi-Fi/LAN
 * (IP:9100) receipt printer, paper width, auto-print and test print.
 * Settings are per-device and saved immediately.
 */
@Composable
fun PrinterSettingsSection(session: Session) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var settings by remember { mutableStateOf(PrinterPrefs.load(context)) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var printing by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<Pair<String, Boolean>?>(null) } // msg to isError
    var ipError by remember { mutableStateOf<String?>(null) }
    var portError by remember { mutableStateOf<String?>(null) }
    var ipText by remember { mutableStateOf(settings.wifiIp) }
    var portText by remember { mutableStateOf(settings.wifiPort.toString()) }

    fun update(new: PrinterSettings) {
        settings = new
        PrinterPrefs.save(context, new)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        refreshTick++
        result = if (granted) null
        else context.getString(R.string.printer_permission_denied) to true
    }
    val hasPermission = remember(refreshTick) { ReceiptPrinter.hasBluetoothPermission(context) }
    val btSupported = remember { ReceiptPrinter.bluetoothSupported(context) }
    val btEnabled = remember(refreshTick) { ReceiptPrinter.bluetoothEnabled(context) }
    val paired = remember(refreshTick, settings.connection) {
        if (settings.connection == PrinterConnection.BLUETOOTH)
            ReceiptPrinter.pairedDevices(context) else emptyList()
    }

    Text(stringResource(R.string.printer_title), style = MaterialTheme.typography.titleMedium, color = VexoraColors.Navy)
    Text(
        stringResource(R.string.printer_subtitle) + " " +
            stringResource(R.string.printer_pair_first),
        color = VexoraColors.Muted, style = MaterialTheme.typography.bodyMedium
    )
    MessageBanner(result?.first, isError = result?.second ?: true)

    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PrinterConnection.entries.forEach { option ->
            FilterChip(
                selected = settings.connection == option,
                onClick = {
                    result = null
                    update(settings.copy(connection = option))
                    if (option == PrinterConnection.BLUETOOTH &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                        !ReceiptPrinter.hasBluetoothPermission(context)
                    ) {
                        permissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                    }
                },
                label = { Text(option.localizedLabel()) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = VexoraColors.ElectricBlue,
                    selectedLabelColor = Color.White, containerColor = Color.White
                )
            )
        }
    }

    when (settings.connection) {
        PrinterConnection.NONE -> Text(
            stringResource(R.string.printer_no_printer_note),
            color = VexoraColors.Muted, style = MaterialTheme.typography.bodyMedium
        )
        PrinterConnection.BLUETOOTH -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when {
                !btSupported -> Text(
                    stringResource(R.string.printer_no_bt_support),
                    color = VexoraColors.Muted, style = MaterialTheme.typography.bodyMedium
                )
                !hasPermission -> {
                    Text(
                        stringResource(R.string.printer_permission_needed),
                        color = VexoraColors.Muted, style = MaterialTheme.typography.bodyMedium
                    )
                    GradientButton(
                        text = stringResource(R.string.printer_allow_permission), icon = Icons.Filled.Bluetooth,
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                permissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                            }
                        }
                    )
                }
                !btEnabled -> {
                    Text(
                        stringResource(R.string.printer_bt_off),
                        color = VexoraColors.Muted, style = MaterialTheme.typography.bodyMedium
                    )
                    GradientButton(
                        text = stringResource(R.string.printer_open_bt_settings), icon = Icons.Filled.Bluetooth,
                        onClick = {
                            context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                        }
                    )
                }
                paired.isEmpty() -> {
                    Text(
                        stringResource(R.string.printer_no_paired),
                        color = VexoraColors.Muted, style = MaterialTheme.typography.bodyMedium
                    )
                    GradientButton(
                        text = stringResource(R.string.printer_open_bt_settings), icon = Icons.Filled.Bluetooth,
                        onClick = {
                            context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                        }
                    )
                }
                else -> paired.forEach { device ->
                    val selected = settings.bluetoothAddress == device.address
                    Box(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                            .background(if (selected) Color(0xFFE3EEFD) else Color.White)
                            .clickable {
                                result = null
                                update(
                                    settings.copy(
                                        bluetoothAddress = device.address,
                                        bluetoothName = device.name
                                    )
                                )
                            }.padding(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Filled.Bluetooth, contentDescription = null,
                                tint = VexoraColors.ElectricBlue
                            )
                            Spacer(Modifier.size(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    device.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = VexoraColors.Navy
                                )
                                Text(
                                    device.address, color = VexoraColors.Muted,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            if (selected) Text(
                                stringResource(R.string.common_selected_caps), fontWeight = FontWeight.Bold,
                                color = VexoraColors.ElectricBlue,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.printer_paired_devices), Modifier.weight(1f), color = VexoraColors.Muted,
                    style = MaterialTheme.typography.bodyMedium
                )
                IconButton(onClick = { refreshTick++ }) {
                    Icon(
                        Icons.Filled.Refresh, contentDescription = stringResource(R.string.printer_refresh_paired),
                        tint = VexoraColors.ElectricBlue
                    )
                }
                TextButton(onClick = {
                    context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                }) { Text(stringResource(R.string.printer_pair_new)) }
            }
        }
        PrinterConnection.WIFI -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                stringResource(R.string.printer_wifi_note),
                color = VexoraColors.Muted, style = MaterialTheme.typography.bodyMedium
            )
            VexoraTextField(
                value = ipText,
                onValueChange = { value ->
                    ipText = value
                    val ip = value.trim()
                    ipError = when {
                        ip.isEmpty() -> null
                        PrinterLogic.isValidIp(ip) -> null
                        else -> "Enter a valid IP, e.g. 192.168.1.50"
                    }
                    if (ipError == null) update(settings.copy(wifiIp = ip))
                },
                label = stringResource(R.string.printer_ip_address), icon = Icons.Filled.Wifi,
                keyboardType = KeyboardType.Number, error = ipError,
                placeholder = stringResource(R.string.printer_ip_hint)
            )
            VexoraTextField(
                value = portText,
                onValueChange = { value ->
                    portText = value.filter { it.isDigit() }.take(5)
                    val port = portText.toIntOrNull()
                    portError = when {
                        portText.isEmpty() -> "Port is required (usually 9100)"
                        port != null && PrinterLogic.isValidPort(port) -> null
                        else -> "Port must be 1-65535"
                    }
                    if (portError == null && port != null) {
                        update(settings.copy(wifiPort = port))
                    }
                },
                label = stringResource(R.string.printer_port), keyboardType = KeyboardType.Number, error = portError
            )
        }
    }

    if (settings.connection != PrinterConnection.NONE) {
        Text(stringResource(R.string.printer_paper_width), style = MaterialTheme.typography.titleMedium, color = VexoraColors.Navy)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PaperWidth.entries.forEach { paper ->
                FilterChip(
                    selected = settings.paperWidth == paper,
                    onClick = { update(settings.copy(paperWidth = paper)) },
                    label = { Text(stringResource(R.string.printer_paper_label, paper.label, paper.charsPerLine)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = VexoraColors.ElectricBlue,
                        selectedLabelColor = Color.White, containerColor = Color.White
                    )
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.printer_auto_print),
                    style = MaterialTheme.typography.titleMedium, color = VexoraColors.Navy
                )
                Text(
                    if (settings.isConfigured) stringResource(R.string.printer_auto_print_note)
                    else stringResource(R.string.printer_setup_first),
                    color = VexoraColors.Muted, style = MaterialTheme.typography.bodyMedium
                )
            }
            Switch(
                checked = settings.autoPrint,
                onCheckedChange = { update(settings.copy(autoPrint = it)) },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = VexoraColors.ElectricBlue
                )
            )
        }

        GradientButton(
            text = if (settings.isConfigured) stringResource(R.string.printer_test_print_summary, settings.summary)
            else stringResource(R.string.printer_test_print),
            icon = Icons.Filled.Print, loading = printing,
            enabled = settings.isConfigured,
            onClick = {
                if (printing) return@GradientButton
                printing = true
                result = null
                scope.launch {
                    val error = ReceiptPrinter.print(
                        context, settings,
                        PrinterLogic.testBytes(session.tenant, settings.paperWidth)
                    )
                    printing = false
                    result = if (error == null) "Test receipt sent to printer." to false
                    else error to true
                }
            }
        )
        Spacer(Modifier.height(4.dp))
    }
}
