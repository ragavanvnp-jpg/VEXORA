package com.vexora.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vexora.app.ui.components.GradientButton
import com.vexora.app.ui.components.VexoraLogo
import com.vexora.app.ui.components.VexoraMark
import com.vexora.app.ui.theme.VexoraColors
import kotlinx.coroutines.delay

/** Premium animated splash: logo rises and settles, chrome ring pulses, gold bar sweeps. */
@Composable
fun SplashScreen(hasSession: Boolean, sessionChecked: Boolean, onFinished: (Boolean) -> Unit) {
    val logoScale = remember { Animatable(0.72f) }
    val fade = remember { Animatable(0f) }
    val rise = remember { Animatable(36f) }

    LaunchedEffect(Unit) {
        fade.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(Unit) {
        logoScale.animateTo(1f, tween(950, easing = FastOutSlowInEasing))
        logoScale.animateTo(1.04f, tween(500, easing = FastOutSlowInEasing))
        logoScale.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(Unit) {
        rise.animateTo(0f, tween(850, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(sessionChecked) {
        if (sessionChecked) {
            delay(1900)
            onFinished(hasSession)
        }
    }

    val pulse = rememberInfiniteTransition(label = "ring")
    val ringScale by pulse.animateFloat(
        initialValue = 1f, targetValue = 1.16f,
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Reverse),
        label = "ringScale"
    )
    val ringAlpha by pulse.animateFloat(
        initialValue = 0.55f, targetValue = 0.12f,
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Reverse),
        label = "ringAlpha"
    )
    val sweep = rememberInfiniteTransition(label = "sweep")
    val sweepFraction by sweep.animateFloat(
        initialValue = 0.08f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1200, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "sweepFraction"
    )

    Box(
        Modifier.fillMaxSize().background(VexoraColors.HeroGradient),
        contentAlignment = Alignment.Center
    ) {
        // Soft brand glows
        Box(
            Modifier.align(Alignment.TopEnd).offset(x = 70.dp, y = (-70).dp).size(240.dp)
                .clip(CircleShape).background(VexoraColors.SkyBlue.copy(alpha = 0.16f))
        )
        Box(
            Modifier.align(Alignment.BottomStart).offset(x = (-80).dp, y = 80.dp).size(220.dp)
                .clip(CircleShape).background(VexoraColors.Orange.copy(alpha = 0.12f))
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 32.dp)
                .alpha(fade.value)
                .offset(y = rise.value.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Box(
                    Modifier.size(308.dp).scale(ringScale)
                        .border(2.dp, VexoraColors.SkyBlue.copy(alpha = ringAlpha), CircleShape)
                )
                Box(
                    Modifier.size(284.dp)
                        .border(1.dp, VexoraColors.Silver.copy(alpha = 0.35f), CircleShape)
                )
                VexoraLogo(size = 268, modifier = Modifier.scale(logoScale.value))
            }
            Spacer(Modifier.height(34.dp))
            Box(
                Modifier.width(150.dp).height(4.dp).clip(RoundedCornerShape(2.dp))
                    .background(Color.White.copy(alpha = 0.16f))
            ) {
                Box(
                    Modifier.fillMaxWidth(sweepFraction).height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(VexoraColors.AccentGradient)
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                "Loading your workspace…",
                color = VexoraColors.Silver, fontSize = 13.sp
            )
        }
    }
}

@Composable
fun WelcomeScreen(
    firebaseConfigured: Boolean,
    onCreateCompany: () -> Unit,
    onLogin: () -> Unit
) {
    Column(
        Modifier.fillMaxSize().background(VexoraColors.Background)
            .verticalScroll(rememberScrollState())
    ) {
        Box(
            Modifier.fillMaxWidth().background(VexoraColors.HeroGradient)
                .padding(horizontal = 28.dp, vertical = 44.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                VexoraLogo(size = 252)
            }
        }

        Column(Modifier.padding(horizontal = 24.dp, vertical = 26.dp)) {
            Text(
                "Run your whole business from one smart platform.",
                style = MaterialTheme.typography.headlineMedium,
                color = VexoraColors.Navy
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "Inventory, sales, customers and staff — with secure company-wise " +
                    "data isolation and role-based access for your whole team.",
                style = MaterialTheme.typography.bodyLarge,
                color = VexoraColors.Muted
            )
            Spacer(Modifier.height(22.dp))

            FeatureRow(
                Icons.Filled.Shield, "Secure multi-tenant data",
                "Every company gets its own isolated workspace (Tenant ID)."
            )
            FeatureRow(
                Icons.Filled.Groups, "Role-based access",
                "Owner, Admin, Manager, Staff and Viewer permissions."
            )
            FeatureRow(
                Icons.Filled.CloudDone, "Cloud sync + offline cache",
                "Firebase cloud with a fast Room database on the device."
            )

            Spacer(Modifier.height(26.dp))
            GradientButton(
                text = "Create Your Company",
                onClick = onCreateCompany,
                icon = Icons.AutoMirrored.Filled.ArrowForward
            )
            Spacer(Modifier.height(12.dp))
            GradientButton(
                text = "Login to VEXORA",
                onClick = onLogin,
                brush = androidx.compose.ui.graphics.Brush.horizontalGradient(
                    listOf(VexoraColors.Navy, Color(0xFF0A2E63))
                )
            )

            if (!firebaseConfigured) {
                Spacer(Modifier.height(18.dp))
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFFFFF3E0)).padding(14.dp)
                ) {
                    Text(
                        "Preview mode: Firebase is not connected yet, so company " +
                            "creation works locally on this device. Add " +
                            "google-services.json to enable cloud login and sync.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF7A4A00), textAlign = TextAlign.Start
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                "VEXORA  •  SMART BUSINESS MANAGEMENT",
                fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp,
                color = VexoraColors.Muted, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun FeatureRow(icon: ImageVector, title: String, subtitle: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 7.dp)
            .clip(RoundedCornerShape(16.dp)).background(Color.White).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(46.dp).clip(RoundedCornerShape(13.dp))
                .background(VexoraColors.PrimaryGradient),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.size(14.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium, color = VexoraColors.Navy)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = VexoraColors.Muted)
        }
    }
}

@Composable
fun AuthTopBar(title: String, subtitle: String, onBack: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().background(VexoraColors.HeroGradient)
            .padding(horizontal = 20.dp, vertical = 26.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                VexoraMark(width = 76)
                Spacer(Modifier.size(14.dp))
                Column {
                    Text(
                        "VEXORA", color = Color.White, fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp
                    )
                    Text(
                        "SMART BUSINESS MANAGEMENT", color = VexoraColors.SkyBlue,
                        fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            Text(title, style = MaterialTheme.typography.headlineMedium, color = Color.White)
            Spacer(Modifier.height(6.dp))
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = VexoraColors.Silver)
            TextButton(onClick = onBack, modifier = Modifier.offset(x = (-12).dp)) {
                Text("‹  Back", color = VexoraColors.SkyBlue, fontWeight = FontWeight.Bold)
            }
        }
    }
}
