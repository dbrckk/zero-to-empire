package com.zerotoempire.game

import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun PremiumProgressionStrip(state: GameState) {
    val next = ContentUnlocks.nextHiddenBusiness(state)
    val era = EmpireEras.current(state.eraLifetimeCash)
    val unlockProgress = if (next == null) 1f else ContentUnlocks.progressToNextUnlock(state)
    val context = LocalContext.current
    val animatedProgress = animateFloatAsState(
        targetValue = unlockProgress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = MotionQuality.animationDuration(context, 620)),
        label = "unlock-progress",
    )
    EmpirePanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        accent = EmpireColors.Cyan,
    ) {
        Column(Modifier.padding(horizontal = 15.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.strip_momentum), color = EmpireColors.Cyan, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.5.sp)
                    Text(if (next == null) stringResource(R.string.strip_all_revealed) else stringResource(R.string.strip_next, next.let { businessName(it) }), color = EmpireColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Black)
                }
                Text(stringResource(R.string.strip_era, era.index + 1), color = EmpireColors.Gold, fontSize = 11.sp, fontWeight = FontWeight.Black)
            }
            Spacer(Modifier.height(8.dp))
            EmpireProgressBar(
                progress = unlockProgress,
                animatedFill = animatedProgress,
                accessibilityLabel = if (next == null) stringResource(R.string.strip_all_revealed)
                    else stringResource(R.string.strip_next, businessName(next)),
                modifier = Modifier.fillMaxWidth(),
                color = EmpireColors.Cyan,
                trackColor = EmpireColors.TrackEmpty,
                height = 4.dp,
            )
        }
    }
}
