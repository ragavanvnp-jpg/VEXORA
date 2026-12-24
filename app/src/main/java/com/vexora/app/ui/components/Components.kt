package com.vexora.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vexora.app.R
import com.vexora.app.ui.theme.VexoraColors

@Composable
fun VexoraLogo(size: Int = 96, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.vexora_logo),
        contentDescription = "VEXORA logo",
        modifier = modifier.size(size.dp)
    )
}

/** Cropped emblem from the official logo, for small headers. */
@Composable
fun VexoraMark(width: Int = 72, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.vexora_mark),
        contentDescription = "VEXORA emblem",
        modifier = modifier.width(width.dp)
    )
}

@Composable
fun BrandWordmark(dark: Boolean = true, center: Boolean = true) {
    val align = if (center) Alignment.CenterHorizontally else Alignment.Start
    val textAlign = if (center) TextAlign.Center else TextAlign.Start
    Column(horizontalAlignment = align) {
        Text(
            "VEXORA",
            style = MaterialTheme.typography.displaySmall,
            color = if (dark) Color.White else VexoraColors.Navy,
            textAlign = textAlign
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "SMART BUSINESS MANAGEMENT",
            fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp,
            color = VexoraColors.SkyBlue, textAlign = textAlign
        )
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier.width(72.dp).height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(VexoraColors.AccentGradient)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Your Business. One Smart Platform.",
            style = MaterialTheme.typography.bodyMedium,
            color = if (dark) VexoraColors.Silver else VexoraColors.Muted,
            textAlign = textAlign
        )
    }
}

@Composable
fun GradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    icon: ImageVector? = null,
    brush: Brush = VexoraColors.PrimaryGradient
) {
    val active = enabled && !loading
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .shadow(if (active) 10.dp else 0.dp, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .background(if (active) brush else Brush.horizontalGradient(listOf(Color(0xFFB9C6D8), Color(0xFFB9C6D8))))
            .clickable(enabled = active) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        if (loading) {
            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp), strokeWidth = 3.dp)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                }
                Text(text, color = Color.White, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
fun VexoraTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    isPassword: Boolean = false,
    error: String? = null,
    placeholder: String = ""
) {
    var passwordVisible by remember { mutableStateOf(false) }
    Column(modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            placeholder = { if (placeholder.isNotEmpty()) Text(placeholder) },
            singleLine = true,
            isError = error != null,
            leadingIcon = icon?.let {
                { Icon(it, contentDescription = null, tint = VexoraColors.ElectricBlue) }
            },
            trailingIcon = if (isPassword) {
                {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = if (passwordVisible) "Hide password" else "Show password"
                        )
                    }
                }
            } else null,
            visualTransformation = if (isPassword && !passwordVisible)
                PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = VexoraColors.ElectricBlue,
                focusedLabelColor = VexoraColors.ElectricBlue,
                unfocusedContainerColor = Color.White,
                focusedContainerColor = Color.White
            ),
            modifier = Modifier.fillMaxWidth()
        )
        if (error != null) {
            Text(
                error, color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(start = 6.dp, top = 4.dp)
            )
        }
    }
}

@Composable
fun MessageBanner(message: String?, isError: Boolean = true) {
    if (message.isNullOrBlank()) return
    Box(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (isError) Color(0xFFFFE9E9) else Color(0xFFE3F6E9))
            .padding(14.dp)
    ) {
        Text(
            message,
            color = if (isError) Color(0xFF9B1C1C) else Color(0xFF14632F),
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
fun OrDivider() {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f).height(1.dp).background(VexoraColors.Silver))
        Text("  OR  ", color = VexoraColors.Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Box(Modifier.weight(1f).height(1.dp).background(VexoraColors.Silver))
    }
}
