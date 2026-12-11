package com.nourgad.sahtein

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nourgad.sahtein.data.Prefs
import com.nourgad.sahtein.ui.SahteinTheme

class HealthRationaleActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val ar = Prefs.isArabic(this)
        setContent {
            SahteinTheme {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text(if (ar) "خصوصية ربط الصحة" else "Health Connect privacy", style = MaterialTheme.typography.headlineSmall)
                        Text(if (ar) "صحتين بيقرا الخطوات والنوم بس بعد موافقتك. البيانات بتظهر على موبايلك بس، ومش بتتبعت لسيرفرنا ولا لأي إعلانات. وتقدر تلغي الصلاحية من إعدادات Health Connect." else "Sahtein reads steps and sleep only with your permission. Readings are displayed locally, never sent to our servers or advertisers. Revoke permissions in Health Connect settings at any time.")
                        Button(onClick = { finish() }) { Text(if (ar) "قفل" else "Close") }
                    }
                }
            }
        }
    }
}
