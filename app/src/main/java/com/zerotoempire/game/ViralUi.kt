package com.zerotoempire.game

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class EmpireSharePayload(
    val card: ShareCardData,
    val text: String,
    val chooserTitle: String,
    val hasMilestone: Boolean,
)

@Composable
internal fun rememberEmpireSharePayload(state: GameState, meta: PlayerMeta): EmpireSharePayload {
    val milestone = ViralMilestones.latestUnlocked(state.eraLifetimeCash)
    val headline = if (milestone != null) {
        shareMilestoneHeadline(milestone)
    } else {
        stringResource(R.string.share_early_headline)
    }
    val body = if (milestone != null) {
        shareMilestoneBody(milestone)
    } else {
        stringResource(R.string.share_early_body)
    }
    val chooserTitle = stringResource(R.string.share_chooser_title)
    val era = EmpireEras.current(state.eraLifetimeCash)
    val dynasty = DynastyProgression.status(state, meta)
    val ownedDistricts = state.businesses.count { it.level > 0 }
    val signature = stringResource(
        R.string.share_empire_signature,
        eraName(era),
        dynasty.rank.level,
        EmpireNumberFormat.money(state.eraLifetimeCash),
    )
    val card = ShareCardData(
        kicker = stringResource(R.string.share_card_kicker),
        originLabel = stringResource(R.string.share_city_origin),
        currentLabel = stringResource(R.string.share_city_current),
        originEra = eraName(EmpireEras.current(0.0)),
        eraIndex = era.index,
        districtsLabel = stringResource(R.string.share_city_districts, ownedDistricts, state.businesses.size),
        ownedDistricts = ownedDistricts,
        standBuilt = state.businesses.any { it.id == 0 && it.level > 0 },
        genreLabel = stringResource(R.string.share_city_genre),
        headline = headline,
        body = body,
        eraLabel = stringResource(R.string.share_card_era),
        eraValue = eraName(era),
        dynastyLabel = stringResource(R.string.share_card_dynasty),
        dynastyValue = stringResource(R.string.share_card_dynasty_value, dynasty.rank.level, dynasty.rank.title),
        capitalLabel = stringResource(R.string.share_card_lifetime),
        capitalValue = EmpireNumberFormat.money(state.eraLifetimeCash),
        signature = signature,
        tagline = stringResource(R.string.share_card_tagline),
        playLabel = stringResource(R.string.share_card_play),
    )
    val shareText = buildString {
        append(headline)
        append("\n")
        append(body)
        append("\n")
        append(signature)
        append("\n\nZERO → EMPIRE")
    }
    return EmpireSharePayload(card, shareText, chooserTitle, milestone != null)
}

internal data class EmpireShareAction(val preparing: Boolean, val perform: () -> Unit)

@Composable
internal fun rememberEmpireShareAction(payload: EmpireSharePayload): EmpireShareAction {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val preparing = remember { mutableStateOf(false) }
    return EmpireShareAction(preparing.value) {
        if (!preparing.value) {
            preparing.value = true
            scope.launch {
                try {
                    val intent = withContext(Dispatchers.IO) {
                        EmpireShareCard.prepareIntent(context.applicationContext, payload.card, payload.text)
                    }
                    if (owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        val imageOpened = intent != null && runCatching {
                            context.startActivity(Intent.createChooser(intent, payload.chooserTitle))
                        }.isSuccess
                        if (!imageOpened) {
                            val fallback = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, payload.text)
                            }
                            runCatching { context.startActivity(Intent.createChooser(fallback, payload.chooserTitle)) }
                        }
                    }
                } finally {
                    preparing.value = false
                }
            }
        }
    }
}

@Composable
fun ViralShareChip(state: GameState, meta: PlayerMeta, compact: Boolean = false) {
    val payload = rememberEmpireSharePayload(state, meta)
    val action = rememberEmpireShareAction(payload)
    val label = stringResource(when {
        action.preparing -> R.string.share_card_preparing
        payload.hasMilestone -> R.string.share_milestone
        else -> R.string.share_empire_card
    })
    EmpirePanel(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .semantics {
                contentDescription = label
                liveRegion = LiveRegionMode.Polite
            }
            .clickable(enabled = !action.preparing, role = Role.Button, onClick = action.perform),
        shape = RoundedCornerShape(50),
        accent = EmpireColors.Cyan,
        strong = payload.hasMilestone,
    ) {
        Row(
            modifier = if (compact) Modifier.padding(11.dp) else Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MetaSprite(MetaSpriteKind.SHARE, size = 24.dp, active = !action.preparing)
            if (!compact) {
                Spacer(Modifier.width(6.dp))
                Text(
                    label,
                    color = EmpireColors.Cyan,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Black,
                )
            }
        }
    }
}
