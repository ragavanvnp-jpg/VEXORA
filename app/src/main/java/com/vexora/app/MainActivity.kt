package com.vexora.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.vexora.app.ui.navigation.VexoraNav
import com.vexora.app.ui.theme.VexoraColors
import com.vexora.app.ui.theme.VexoraTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            VexoraTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = VexoraColors.Background) {
                    VexoraNav()
                }
            }
        }
    }
}
