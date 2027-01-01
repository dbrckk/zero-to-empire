package com.zerotoempire.game

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun StartupScreen(state: StartupState, retry: () -> Unit) {
    val failed = state == StartupState.ERROR
    Box(Modifier.fillMaxSize().background(EmpireColors.Void), contentAlignment = Alignment.Center) {
        Image(androidx.compose.ui.res.painterResource(CityArt.horizons.first()), null,
            Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
            listOf(Color(0x75061022), EmpireColors.Void),
        )))
        Column(
            Modifier.safeDrawingPadding().widthIn(max = 440.dp).fillMaxWidth()
                .verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            CityEmblem(4, 76.dp)
            Text("Zero to Empire", fontFamily = EmpireTitleFont, fontSize = 30.sp,
                color = EmpireColors.GoldBright, textAlign = TextAlign.Center)
            Text(
                if (failed) campaignText("Sauvegarde inaccessible", "Save unavailable")
                else campaignText("Chargement de ton empire…", "Loading your empire…"),
                modifier = Modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite },
                color = EmpireColors.TextPrimary, textAlign = TextAlign.Center,
            )
            if (failed) {
                Text(
                    campaignText(
                        "Vérifie l’espace disponible sur ton appareil, puis réessaie. Tes fichiers de sauvegarde sont conservés.",
                        "Check your device storage, then try again. Your save files are kept.",
                    ),
                    color = EmpireColors.TextSecondary, textAlign = TextAlign.Center,
                )
                EmpireGoldButton(campaignText("Réessayer", "Retry"), retry, Modifier.fillMaxWidth())
            } else if (!MotionQuality.reducedMotion(LocalContext.current)) {
                CircularProgressIndicator(Modifier.size(24.dp), color = EmpireColors.Cyan, strokeWidth = 2.dp)
            }
        }
    }
}
