package com.vexora.app.ui.components

import com.vexora.app.R

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vexora.app.ui.theme.VexoraColors

/**
 * Outlined select field (same style as [VexoraTextField]) that opens a
 * searchable dialog - used for long lists like countries and districts.
 * [onManualEntry], when provided, adds an stringResource(R.string.loc_other_manual) row.
 */
@Composable
fun SearchableSelectField(
    value: String,
    label: String,
    options: List<String>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    placeholder: String = "",
    enabled: Boolean = true,
    error: String? = null,
    onManualEntry: (() -> Unit)? = null
) {
    var showDialog by remember { mutableStateOf(false) }

    Column(modifier.fillMaxWidth()) {
        Box {
            OutlinedTextField(
                value = value,
                onValueChange = {},
                readOnly = true,
                enabled = enabled,
                label = { Text(label) },
                placeholder = {
                    if (placeholder.isNotEmpty()) Text(placeholder, color = VexoraColors.Muted)
                },
                singleLine = true,
                isError = error != null,
                leadingIcon = icon?.let {
                    { Icon(it, contentDescription = null, tint = VexoraColors.ElectricBlue) }
                },
                trailingIcon = {
                    Icon(
                        Icons.Filled.ArrowDropDown, contentDescription = stringResource(R.string.common_select_label, label),
                        tint = VexoraColors.ElectricBlue, modifier = Modifier.size(28.dp)
                    )
                },
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = VexoraColors.Ink),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = VexoraColors.Ink,
                    unfocusedTextColor = VexoraColors.Ink,
                    disabledTextColor = VexoraColors.Ink,
                    focusedBorderColor = VexoraColors.ElectricBlue,
                    unfocusedBorderColor = VexoraColors.Muted,
                    focusedLabelColor = VexoraColors.ElectricBlue,
                    unfocusedLabelColor = VexoraColors.Muted,
                    unfocusedContainerColor = Color.White,
                    focusedContainerColor = Color.White,
                    disabledContainerColor = Color.White
                ),
                modifier = Modifier.fillMaxWidth()
            )
            // Transparent overlay so the whole field is one big tap target.
            Box(
                Modifier.matchParentSize()
                    .clickable(enabled = enabled) { showDialog = true }
            )
        }
        if (error != null) {
            Text(
                localizedMessage(error) ?: error, color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(start = 6.dp, top = 4.dp)
            )
        }
    }

    if (showDialog) {
        var query by remember { mutableStateOf("") }
        val filtered = remember(query, options) {
            val q = query.trim().lowercase()
            if (q.isEmpty()) options
            else options.filter { it.lowercase().contains(q) }
        }
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(label.removeSuffix(" *"), color = VexoraColors.Navy) },
            text = {
                Column {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text(stringResource(R.string.common_search_hint), color = VexoraColors.Muted) },
                        leadingIcon = {
                            Icon(Icons.Filled.Search, contentDescription = null,
                                tint = VexoraColors.ElectricBlue)
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = VexoraColors.Ink,
                            unfocusedTextColor = VexoraColors.Ink,
                            cursorColor = VexoraColors.ElectricBlue,
                            focusedBorderColor = VexoraColors.ElectricBlue,
                            unfocusedContainerColor = Color.White,
                            focusedContainerColor = Color.White
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    LazyColumn(Modifier.heightIn(max = 380.dp)) {
                        items(filtered, key = { it }) { option ->
                            val selected = option == value
                            Row(
                                Modifier.fillMaxWidth()
                                    .clickable {
                                        onSelect(option)
                                        showDialog = false
                                    }
                                    .padding(horizontal = 6.dp, vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    option,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (selected) VexoraColors.ElectricBlue
                                        else VexoraColors.Ink,
                                    fontWeight = if (selected) FontWeight.Bold
                                        else FontWeight.Normal,
                                    modifier = Modifier.weight(1f)
                                )
                                if (selected) {
                                    Icon(Icons.Filled.Check, contentDescription = stringResource(R.string.common_selected),
                                        tint = VexoraColors.ElectricBlue)
                                }
                            }
                        }
                        if (filtered.isEmpty()) {
                            item {
                                Text(
                                    stringResource(R.string.common_no_matches),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = VexoraColors.Muted,
                                    modifier = Modifier.padding(6.dp)
                                )
                            }
                        }
                        if (onManualEntry != null) {
                            item {
                                Text(
                                    stringResource(R.string.loc_other_manual),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = VexoraColors.ElectricBlue,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.fillMaxWidth()
                                        .clickable {
                                            showDialog = false
                                            onManualEntry()
                                        }
                                        .padding(horizontal = 6.dp, vertical = 13.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text(stringResource(R.string.common_cancel), color = VexoraColors.ElectricBlue, fontWeight = FontWeight.Bold)
                }
            },
            containerColor = Color.White,
            shape = RoundedCornerShape(20.dp)
        )
    }
}
