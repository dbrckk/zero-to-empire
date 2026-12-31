package com.zerotoempire.game

import android.content.Intent
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.TextButton
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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
    val alternateCards: List<ShareCardData> = emptyList(),
)

internal fun cityPostcardUnlocked(businesses: List<Business>): Boolean =
    businesses.any { it.id == 0 && it.level >= 10 } || businesses.count { it.level > 0 } >= 2

@Composable
internal fun rememberEmpireSharePayload(
    state: GameState,
    meta: PlayerMeta,
    personalize: Boolean = false,
    featuredBusinessId: Int? = null,
): EmpireSharePayload {
    val landmarks = remember(state.businesses) {
        state.businesses.filter { it.level > 0 && canonicalBusinessRasterRes(it.id, it.level) != null }
            .sortedByDescending { it.id }
    }
    val featured = landmarks.firstOrNull { it.id == featuredBusinessId } ?: landmarks.firstOrNull()
    val stand = state.businesses.firstOrNull { it.id == 0 }
    val firstEvolution = (stand?.level ?: 0) >= 10
    val ownedDistricts = state.businesses.count { it.level > 0 }
    val hasSecondDistrict = ownedDistricts > 1
    val milestone = ViralMilestones.latestUnlocked(state.eraLifetimeCash)
    val headline = when {
        milestone != null -> shareMilestoneHeadline(milestone)
        hasSecondDistrict -> stringResource(R.string.share_city_expansion_headline)
        firstEvolution -> stringResource(R.string.share_city_evolution_headline)
        else -> stringResource(R.string.share_early_headline)
    }
    val body = when {
        milestone != null -> shareMilestoneBody(milestone)
        hasSecondDistrict -> stringResource(R.string.share_city_expansion_body, ownedDistricts)
        firstEvolution -> stringResource(R.string.share_city_evolution_body)
        else -> stringResource(R.string.share_early_body)
    }
    val chooserTitle = stringResource(R.string.share_chooser_title)
    val era = EmpireEras.current(state.eraLifetimeCash)
    val dynasty = DynastyProgression.status(state, meta)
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
        skyline = featured?.let { earnedShareSkyline(landmarks, it) }.orEmpty(),
        featuredDistrict = featured?.let { businessName(it) },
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
    val invitation = stringResource(R.string.share_city_invitation)
    val shareText = buildString {
        append(headline)
        append("\n")
        append(body)
        append("\n")
        append(signature)
        append("\n\n")
        append(invitation)
        append("\nZERO → EMPIRE")
    }
    val alternateCards = if (personalize) {
        val cards = mutableListOf<ShareCardData>()
        for (district in landmarks) {
            if (district.id == featured?.id) continue
            cards += card.copy(
                skyline = earnedShareSkyline(landmarks, district),
                featuredDistrict = businessName(district),
            )
        }
        cards.toList()
    } else {
        emptyList()
    }
    return EmpireSharePayload(
        card, shareText, chooserTitle, milestone != null || firstEvolution || hasSecondDistrict,
        alternateCards,
    )
}

private fun earnedShareSkyline(landmarks: List<Business>, featured: Business): List<Int> =
    (landmarks.filter { it.id != featured.id }.take(2).asReversed() + featured)
        .mapNotNull { canonicalBusinessRasterRes(it.id, it.level) }

@Composable
internal fun CityProgressPostcard(
    state: GameState,
    meta: PlayerMeta,
    onPreview: (EmpireSharePayload) -> Unit,
) {
    val payload = rememberEmpireSharePayload(state, meta, personalize = true)
    val skyline = payload.card.skyline
    EmpirePanel(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
        shape = RoundedCornerShape(18.dp),
        accent = EmpireColors.Gold,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                stringResource(R.string.share_city_postcard_title),
                color = EmpireColors.GoldBright, fontSize = 12.sp, fontWeight = FontWeight.Black,
            )
            Row(
                modifier = Modifier.fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(EmpireColors.Void, EmpireColors.Cyan.copy(alpha = .16f))), RoundedCornerShape(14.dp))
                    .padding(horizontal = 6.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.Bottom,
            ) {
                skyline.forEachIndexed { index, raster ->
                    Image(
                        painter = painterResource(raster), contentDescription = null,
                        modifier = Modifier.weight(1f, fill = false).size(if (index == skyline.lastIndex) 80.dp else 58.dp),
                    )
                }
            }
            Text(payload.card.headline, color = EmpireColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(payload.card.districtsLabel, color = EmpireColors.TextSecondary, fontSize = 12.sp)
            TextButton(
                onClick = { onPreview(payload) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics { liveRegion = LiveRegionMode.Polite },
            ) {
                Text(
                    stringResource(R.string.share_city_postcard_preview_action),
                    color = EmpireColors.Cyan, fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

/** Preview and actual export deliberately use the same frozen milestone and art. */
@Composable
internal fun EmpirePostcardPreview(payload: EmpireSharePayload, dismiss: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val cards = remember(payload) { listOf(payload.card) + payload.alternateCards }
    var selectedIndex by remember(payload) { mutableStateOf(0) }
    var choosingDistrict by remember(payload) { mutableStateOf(false) }
    val selectedCard = cards[selectedIndex]
    val shareCaption = if (selectedCard.featuredDistrict != null) {
        payload.text + "\n" + stringResource(R.string.share_city_postcard_landmark_caption, selectedCard.featuredDistrict)
    } else {
        payload.text
    }
    val selectedPayload = remember(payload, selectedCard, shareCaption) {
        payload.copy(card = selectedCard, text = shareCaption, alternateCards = emptyList())
    }
    var image by remember(selectedCard) { mutableStateOf<ImageBitmap?>(null) }
    var finished by remember(selectedCard) { mutableStateOf(false) }
    val action = rememberEmpireShareAction(selectedPayload)
    val scope = rememberCoroutineScope()
    val galleryAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
    var savingToGallery by remember(payload) { mutableStateOf(false) }
    var galleryStatus by remember(selectedCard) { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(context, selectedCard) {
        image = withContext(Dispatchers.IO) {
            EmpireShareCard.renderPreview(context, selectedCard)?.asImageBitmap()
        }
        finished = true
    }
    Dialog(
        onDismissRequest = { if (!savingToGallery) dismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = !savingToGallery,
            dismissOnClickOutside = !savingToGallery,
        ),
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            EmpirePanel(
                modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                accent = EmpireColors.Gold,
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        stringResource(R.string.share_city_postcard_preview_title),
                        modifier = Modifier.fillMaxWidth().semantics { heading() },
                        color = EmpireColors.TextPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    // Reserve space for the controls before sizing the artwork.
                    // Keep the frame in place even while another district renders.
                    BoxWithConstraints(
                        modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                        contentAlignment = Alignment.Center,
                    ) {
                        val aspect = 4f / 5f
                        val artworkWidth = minOf(maxWidth, maxHeight * aspect)
                        Box(
                            modifier = Modifier.width(artworkWidth).aspectRatio(aspect),
                            contentAlignment = Alignment.Center,
                        ) {
                            val preview = image
                            if (preview != null) {
                                Image(
                                    bitmap = preview,
                                    contentDescription = selectedCard.featuredDistrict?.let { district ->
                                        stringResource(
                                            R.string.share_city_postcard_featured_description,
                                            selectedCard.headline, selectedCard.eraValue, selectedCard.districtsLabel, district,
                                        )
                                    } ?: stringResource(
                                        R.string.share_city_postcard_image_description,
                                        selectedCard.headline, selectedCard.eraValue, selectedCard.districtsLabel,
                                    ),
                                    modifier = Modifier.fillMaxWidth().aspectRatio(aspect),
                                )
                            } else if (!finished) {
                                Text(
                                    stringResource(R.string.share_card_preparing),
                                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                    color = EmpireColors.TextSecondary,
                                )
                            }
                        }
                    }
                    if (finished && image == null) {
                        Text(
                            stringResource(R.string.share_city_postcard_preview_unavailable),
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            color = EmpireColors.TextSecondary,
                        )
                    }
                    if (cards.size > 1) {
                        Text(
                            stringResource(
                                R.string.share_city_postcard_landmark,
                                selectedCard.featuredDistrict.orEmpty(), selectedIndex + 1, cards.size,
                            ),
                            modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                            color = EmpireColors.TextSecondary,
                            fontSize = 13.sp,
                        )
                        Box(Modifier.fillMaxWidth()) {
                            TextButton(
                                onClick = {
                                    if (finished && !action.preparing && !savingToGallery) choosingDistrict = true
                                },
                                enabled = finished && !action.preparing && !savingToGallery,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            ) {
                                Text(stringResource(R.string.share_city_postcard_choose_landmark), color = EmpireColors.Cyan)
                            }
                            DropdownMenu(
                                expanded = choosingDistrict && !savingToGallery && !action.preparing,
                                onDismissRequest = { choosingDistrict = false },
                                modifier = Modifier.heightIn(max = 300.dp).widthIn(min = 200.dp, max = 320.dp),
                            ) {
                                cards.forEachIndexed { index, candidate ->
                                    val isCurrent = index == selectedIndex
                                    DropdownMenuItem(
                                        text = { Text(candidate.featuredDistrict.orEmpty()) },
                                        trailingIcon = if (isCurrent) {
                                            { Text("✓", color = EmpireColors.Success) }
                                        } else null,
                                        onClick = {
                                            choosingDistrict = false
                                            selectedIndex = index
                                        },
                                        modifier = Modifier.heightIn(min = 48.dp).semantics { selected = isCurrent },
                                    )
                                }
                            }
                        }
                    }
                    EmpireGoldButton(
                        text = stringResource(if (action.preparing) R.string.share_card_preparing else R.string.share_city_postcard_action),
                        onClick = {
                            if (!savingToGallery && cards[selectedIndex] == selectedCard) action.perform()
                        },
                        enabled = finished && !action.preparing && !savingToGallery,
                        modifier = Modifier.fillMaxWidth(),
                        maxTextLines = 2,
                    )
                    if (galleryAvailable) {
                        galleryStatus?.let { saved ->
                            Text(
                                stringResource(
                                    if (saved) R.string.share_city_postcard_gallery_saved
                                    else R.string.share_city_postcard_gallery_failed,
                                ),
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                color = if (saved) EmpireColors.Success else EmpireColors.TextSecondary,
                                fontSize = 12.sp,
                            )
                        }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        if (galleryAvailable) {
                            TextButton(
                                onClick = {
                                    if (finished && !action.preparing && !savingToGallery &&
                                        cards[selectedIndex] == selectedCard
                                    ) {
                                        galleryStatus = null
                                        savingToGallery = true
                                        scope.launch {
                                            try {
                                                galleryStatus = withContext(Dispatchers.IO) {
                                                    EmpireShareCard.saveToGallery(context, selectedCard)
                                                }
                                            } finally {
                                                savingToGallery = false
                                            }
                                        }
                                    }
                                },
                                enabled = finished && !action.preparing && !savingToGallery,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            ) {
                                Text(
                                    stringResource(
                                        if (savingToGallery) R.string.share_card_preparing
                                        else R.string.share_city_postcard_gallery_action,
                                    ),
                                )
                            }
                        }
                        TextButton(
                            onClick = dismiss,
                            enabled = !savingToGallery,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) {
                            Text(stringResource(R.string.share_city_postcard_preview_close), color = EmpireColors.Cyan)
                        }
                    }
                }
            }
        }
    }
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
