package com.vexora.app

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.vexora.app.data.i18n.LanguageManager
import com.vexora.app.ui.navigation.VexoraNav
import com.vexora.app.ui.theme.VexoraColors
import com.vexora.app.ui.theme.VexoraTheme

class MainActivity : ComponentActivity() {

    // Apply the user's chosen app language (v1.5.0) before any UI is created.
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LanguageManager.wrap(newBase))
    }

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
