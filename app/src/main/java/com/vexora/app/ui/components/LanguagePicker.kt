package com.vexora.app.ui.components

import android.app.Activity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.vexora.app.R
import com.vexora.app.core.model.LanguageLogic
import com.vexora.app.data.i18n.LanguageManager
import com.vexora.app.ui.theme.VexoraColors

/**
 * Language selector (v1.5.0): every language listed in its own script.
 * Selecting saves the choice and recreates the activity so the whole UI
 * (including RTL layout for Arabic/Urdu/Pashto/Persian) switches at once.
 */
@Composable
fun LanguageSettingsSection() {
    val context = LocalContext.current
    var currentCode by remember { mutableStateOf(LanguageManager.savedCode(context)) }
    val systemLabel = stringResource(R.string.language_system_default)
    val options = listOf(systemLabel) + LanguageLogic.languages.map { it.nativeName }
    val currentLabel = LanguageLogic.byCode(currentCode)?.nativeName ?: systemLabel

    Column {
        Text(
            stringResource(R.string.language_title),
            style = MaterialTheme.typography.titleMedium, color = VexoraColors.Navy
        )
        Spacer(Modifier.height(10.dp))
        SearchableSelectField(
            value = currentLabel,
            label = stringResource(R.string.language_choose),
            options = options,
            onSelect = { picked ->
                val code = if (picked == systemLabel) ""
                    else LanguageLogic.languages.firstOrNull { it.nativeName == picked }?.code ?: ""
                if (code != currentCode) {
                    LanguageManager.save(context, code)
                    currentCode = code
                    (context as? Activity)?.recreate()
                }
            }
        )
        Spacer(Modifier.height(6.dp))
        Text(
            stringResource(R.string.language_receipt_note),
            style = MaterialTheme.typography.bodyMedium, color = VexoraColors.Muted
        )
    }
}

/**
 * Registration language selector: prefilled with the suggested language for
 * the chosen country (unless the user already picked one), changeable.
 * Does not recreate - the choice is applied when registration completes
 * via [onSelect] saving through LanguageManager by the caller on save,
 * or immediately here when [applyImmediately] is true.
 */
@Composable
fun LanguageSelectField(
    selectedCode: String,
    onSelect: (String) -> Unit
) {
    val systemLabel = stringResource(R.string.language_system_default)
    val options = listOf(systemLabel) + LanguageLogic.languages.map { it.nativeName }
    val currentLabel = LanguageLogic.byCode(selectedCode)?.nativeName ?: systemLabel
    SearchableSelectField(
        value = currentLabel,
        label = stringResource(R.string.language_title),
        options = options,
        onSelect = { picked ->
            val code = if (picked == systemLabel) ""
                else LanguageLogic.languages.firstOrNull { it.nativeName == picked }?.code ?: ""
            onSelect(code)
        }
    )
}
