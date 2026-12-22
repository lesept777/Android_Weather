package com.example.meteo.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.meteo.R

/**
 * Écran de démarrage SkyPulse : image plein écran + indicateur animé et message traduit,
 * placés là où se trouvaient le spinner et le texte de l'image d'origine.
 */
@Composable
fun SplashSkyPulse(modifier: Modifier = Modifier) {
    val lg = LocalLangue.current
    Box(modifier.fillMaxSize().background(Color(0xFF1C1B1F))) {
        Image(
            painter = painterResource(R.drawable.splash_skypulse),
            contentDescription = "SkyPulse",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.weight(0.64f))
            CircularProgressIndicator(
                modifier = Modifier.size(52.dp),
                color = Color.White,
                trackColor = Color.White.copy(alpha = 0.25f),
                strokeWidth = 5.dp
            )
            Spacer(Modifier.height(16.dp))
            Text(
                lg.t("Récupération des données météo…", "Fetching weather data…"),
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                style = TextStyle(shadow = Shadow(Color(0x66000000), Offset(0f, 2f), 6f)),
                modifier = Modifier.padding(horizontal = 32.dp)
            )
            Spacer(Modifier.weight(0.36f))
        }
    }
}
