package com.zerotoempire.game

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay

internal enum class CityMood { CALM, BUILDING, MILESTONE, PRESTIGE }

/** Feuille de beats couvrant les 24 paires rôle × action approuvées. */
internal data class CharacterBeat(
    val role: ReviewedCharacterRole,
    val action: ReviewedCharacterAction,
)

internal val characterBeats: List<CharacterBeat> = listOf(
    CharacterBeat(ReviewedCharacterRole.OPERATOR, ReviewedCharacterAction.IDLE),
    CharacterBeat(ReviewedCharacterRole.OPERATOR, ReviewedCharacterAction.WALK),
    CharacterBeat(ReviewedCharacterRole.OPERATOR, ReviewedCharacterAction.WORK),
    CharacterBeat(ReviewedCharacterRole.OPERATOR, ReviewedCharacterAction.CARRY),
    CharacterBeat(ReviewedCharacterRole.OPERATOR, ReviewedCharacterAction.REPAIR),
    CharacterBeat(ReviewedCharacterRole.OPERATOR, ReviewedCharacterAction.CELEBRATE),
    CharacterBeat(ReviewedCharacterRole.TECHNICIAN, ReviewedCharacterAction.IDLE),
    CharacterBeat(ReviewedCharacterRole.TECHNICIAN, ReviewedCharacterAction.WALK),
    CharacterBeat(ReviewedCharacterRole.TECHNICIAN, ReviewedCharacterAction.WORK),
    CharacterBeat(ReviewedCharacterRole.TECHNICIAN, ReviewedCharacterAction.CARRY),
    CharacterBeat(ReviewedCharacterRole.TECHNICIAN, ReviewedCharacterAction.REPAIR),
    CharacterBeat(ReviewedCharacterRole.TECHNICIAN, ReviewedCharacterAction.CELEBRATE),
    CharacterBeat(ReviewedCharacterRole.LOGISTICS, ReviewedCharacterAction.IDLE),
    CharacterBeat(ReviewedCharacterRole.LOGISTICS, ReviewedCharacterAction.WALK),
    CharacterBeat(ReviewedCharacterRole.LOGISTICS, ReviewedCharacterAction.WORK),
    CharacterBeat(ReviewedCharacterRole.LOGISTICS, ReviewedCharacterAction.CARRY),
    CharacterBeat(ReviewedCharacterRole.LOGISTICS, ReviewedCharacterAction.REPAIR),
    CharacterBeat(ReviewedCharacterRole.LOGISTICS, ReviewedCharacterAction.CELEBRATE),
    CharacterBeat(ReviewedCharacterRole.ENGINEER, ReviewedCharacterAction.IDLE),
    CharacterBeat(ReviewedCharacterRole.ENGINEER, ReviewedCharacterAction.WALK),
    CharacterBeat(ReviewedCharacterRole.ENGINEER, ReviewedCharacterAction.WORK),
    CharacterBeat(ReviewedCharacterRole.ENGINEER, ReviewedCharacterAction.CARRY),
    CharacterBeat(ReviewedCharacterRole.ENGINEER, ReviewedCharacterAction.REPAIR),
    CharacterBeat(ReviewedCharacterRole.ENGINEER, ReviewedCharacterAction.CELEBRATE),
)

/**
 * Les placements ambiants gardent leurs actions continues (IDLE/WALK/WORK).
 * Les actions à usage unique (CARRY/REPAIR/CELEBRATE) sont jouées en beat
 * temporaire lors d'un achat, d'un palier ou d'une ascension, puis retour au calme.
 */
internal fun resolveCityAction(
    base: ReviewedCharacterAction,
    role: ReviewedCharacterRole,
    mood: CityMood,
    actorIndex: Int,
): ReviewedCharacterAction = when (mood) {
    CityMood.CALM -> base
    CityMood.BUILDING -> when (role) {
        ReviewedCharacterRole.LOGISTICS -> ReviewedCharacterAction.CARRY
        ReviewedCharacterRole.TECHNICIAN,
        ReviewedCharacterRole.ENGINEER -> ReviewedCharacterAction.REPAIR
        ReviewedCharacterRole.OPERATOR -> ReviewedCharacterAction.CARRY
    }
    CityMood.MILESTONE -> if (actorIndex % 2 == 0) ReviewedCharacterAction.CELEBRATE else ReviewedCharacterAction.WORK
    CityMood.PRESTIGE -> ReviewedCharacterAction.CELEBRATE
}

@Composable
internal fun rememberCityMood(state: GameState?): CityMood {
    var mood by remember { mutableStateOf(CityMood.CALM) }
    var lastPrestige by remember { mutableStateOf(state?.prestigePoints ?: 0) }
    var lastLevels by remember { mutableLongStateOf(state?.businesses?.sumOf { it.level.toLong() } ?: 0L) }
    var lastEra by remember { mutableStateOf(state?.empireLevel ?: 0) }
    val prestige = state?.prestigePoints ?: 0
    val levels = state?.businesses?.sumOf { it.level.toLong() } ?: 0L
    val eraLevel = state?.empireLevel ?: 0
    val tiers = state?.businesses?.sumOf { WorldSpriteRegistry.tierForLevel(it.level) } ?: 0
    var lastTiers by remember { mutableStateOf(tiers) }
    LaunchedEffect(prestige, levels, eraLevel, tiers) {
        if (state == null) return@LaunchedEffect
        val next = when {
            prestige > lastPrestige -> CityMood.PRESTIGE
            eraLevel > lastEra || tiers > lastTiers -> CityMood.MILESTONE
            levels > lastLevels -> CityMood.BUILDING
            else -> {
                lastPrestige = prestige
                lastLevels = levels
                lastEra = eraLevel
                lastTiers = tiers
                return@LaunchedEffect
            }
        }
        lastPrestige = prestige
        lastLevels = levels
        lastEra = eraLevel
        lastTiers = tiers
        mood = next
        delay(if (next == CityMood.PRESTIGE) 4200L else 2200L)
        mood = CityMood.CALM
    }
    return mood
}
