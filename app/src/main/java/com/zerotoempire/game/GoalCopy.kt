package com.zerotoempire.game

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource

/** Localized display copy for Command Center content; progression models stay language-neutral. */
@Composable
internal fun shareMilestoneHeadline(item: ShareMilestone): String {
    val res = when (item.id) {
        "million" -> R.string.share_million_headline
        "billion" -> R.string.share_billion_headline
        "trillion" -> R.string.share_trillion_headline
        "planet" -> R.string.share_planet_headline
        "galaxy" -> R.string.share_galaxy_headline
        else -> null
    }
    return if (res != null) stringResource(res) else item.headline
}

@Composable
internal fun shareMilestoneBody(item: ShareMilestone): String {
    val res = when (item.id) {
        "million" -> R.string.share_million_body
        "billion" -> R.string.share_billion_body
        "trillion" -> R.string.share_trillion_body
        "planet" -> R.string.share_planet_body
        "galaxy" -> R.string.share_galaxy_body
        else -> null
    }
    return if (res != null) stringResource(res) else item.body
}

@Composable
internal fun liveEventName(event: LiveEvent): String {
    val res = when (event.id) {
        "friday_rush" -> R.string.event_friday_rush_name
        "golden_saturday" -> R.string.event_golden_saturday_name
        "legacy_sunday" -> R.string.event_legacy_sunday_name
        else -> null
    }
    return if (res != null) stringResource(res) else event.name
}

@Composable
internal fun liveEventDescription(event: LiveEvent): String {
    val res = when (event.id) {
        "friday_rush" -> R.string.event_friday_rush_desc
        "golden_saturday" -> R.string.event_golden_saturday_desc
        "legacy_sunday" -> R.string.event_legacy_sunday_desc
        else -> null
    }
    return if (res != null) stringResource(res) else event.description
}

@Composable
internal fun upgradeName(upgrade: Upgrade): String {
    val res = when (upgrade.id) {
        "tap" -> R.string.upgrade_tap_name
        "income" -> R.string.upgrade_income_name
        "offline" -> R.string.upgrade_offline_name
        "prestige" -> R.string.upgrade_prestige_name
        else -> null
    }
    return if (res != null) stringResource(res) else upgrade.name
}

@Composable
internal fun upgradeDescription(upgrade: Upgrade): String {
    val res = when (upgrade.id) {
        "tap" -> R.string.upgrade_tap_desc
        "income" -> R.string.upgrade_income_desc
        "offline" -> R.string.upgrade_offline_desc
        "prestige" -> R.string.upgrade_prestige_desc
        else -> null
    }
    return if (res != null) stringResource(res) else upgrade.description
}

@Composable
internal fun eraName(era: EmpireEra): String {
    val res = when (era.index) {
        0 -> R.string.era_0_name
        1 -> R.string.era_1_name
        2 -> R.string.era_2_name
        3 -> R.string.era_3_name
        4 -> R.string.era_4_name
        5 -> R.string.era_5_name
        6 -> R.string.era_6_name
        7 -> R.string.era_7_name
        8 -> R.string.era_8_name
        9 -> R.string.era_9_name
        10 -> R.string.era_10_name
        else -> null
    }
    return if (res != null) stringResource(res) else era.name
}

@Composable
internal fun eraSubtitle(era: EmpireEra): String {
    val res = when (era.index) {
        0 -> R.string.era_0_subtitle
        1 -> R.string.era_1_subtitle
        2 -> R.string.era_2_subtitle
        3 -> R.string.era_3_subtitle
        4 -> R.string.era_4_subtitle
        5 -> R.string.era_5_subtitle
        6 -> R.string.era_6_subtitle
        7 -> R.string.era_7_subtitle
        8 -> R.string.era_8_subtitle
        9 -> R.string.era_9_subtitle
        10 -> R.string.era_10_subtitle
        else -> null
    }
    return if (res != null) stringResource(res) else era.subtitle
}

@Composable
internal fun celebrationTitle(item: MajorCelebration): String {
    if (item.copyId == "new_era" && item.eraIndex != null) {
        EmpireEras.catalog.getOrNull(item.eraIndex)?.let { return eraName(it) }
    }
    val res = when (item.copyId) {
        "milestone", "power_spike" -> R.string.celebration_power_spike_title
        "mass_expansion" -> R.string.celebration_mass_expansion_title
        "challenge_complete" -> R.string.celebration_challenge_title
        "purchase_recovered" -> R.string.celebration_purchase_recovered_title
        "purchase_complete" -> R.string.celebration_purchase_complete_title
        "offline_double" -> R.string.celebration_offline_double_title
        "overdrive" -> R.string.celebration_overdrive_title
        "ascension_complete" -> R.string.celebration_ascension_title
        "save_restored" -> R.string.celebration_save_title
        "daily_drop" -> R.string.celebration_daily_title
        else -> null
    }
    return when {
        res == null -> item.title
        item.copyParams.isEmpty() -> stringResource(res)
        else -> stringResource(res, item.copyParams[0])
    }
}

@Composable
internal fun celebrationSubtitle(item: MajorCelebration): String {
    if (item.copyId == "new_era" && item.eraIndex != null) {
        EmpireEras.catalog.getOrNull(item.eraIndex)?.let { return eraSubtitle(it) }
    }
    val resolvedName = item.businessId
        ?.let { id -> defaultBusinesses().firstOrNull { it.id == id } }
        ?.let { businessName(it) }
        ?: ""
    return when (item.copyId) {
        "milestone" -> stringResource(
            R.string.celebration_milestone_subtitle,
            resolvedName,
            item.businessLevel ?: 0
        )
        "power_spike" -> stringResource(
            R.string.celebration_power_spike_subtitle,
            resolvedName,
            item.businessLevel ?: 0,
            item.copyParams.getOrElse(1) { "" },
            item.copyParams.getOrElse(2) { "" }
        )
        "mass_expansion" -> stringResource(
            R.string.celebration_mass_expansion_subtitle,
            item.copyParams.getOrElse(0) { "" },
            resolvedName
        )
        "challenge_complete" -> stringResource(
            R.string.celebration_challenge_subtitle,
            item.copyParams.getOrElse(0) { "" }
        )
        "purchase_recovered" -> if (item.copyParams.getOrNull(1) == "1") {
            stringResource(R.string.celebration_purchase_recovered_starter)
        } else {
            stringResource(
                R.string.celebration_purchase_recovered_subtitle,
                item.copyParams.getOrElse(0) { "" }
            )
        }
        "purchase_complete" -> stringResource(R.string.celebration_purchase_complete_subtitle)
        "offline_double" -> stringResource(
            R.string.celebration_offline_double_subtitle,
            item.copyParams.getOrElse(0) { "" }
        )
        "overdrive" -> stringResource(R.string.celebration_overdrive_subtitle)
        "ascension_complete" -> stringResource(R.string.celebration_ascension_subtitle)
        "save_restored" -> stringResource(R.string.celebration_save_subtitle)
        "daily_drop" -> if (item.copyParams.getOrNull(1)?.toIntOrNull()?.let { it > 0 } == true) {
            stringResource(
                R.string.celebration_daily_subtitle_boost,
                item.copyParams.getOrElse(0) { "" },
                item.copyParams.getOrElse(1) { "" },
            )
        } else {
            stringResource(R.string.celebration_daily_subtitle, item.copyParams.getOrElse(0) { "" })
        }
        else -> item.subtitle
    }
}

@Composable
internal fun businessName(business: Business): String {
    val res = when (business.id) {
        0 -> R.string.business_0_name
        1 -> R.string.business_1_name
        2 -> R.string.business_2_name
        3 -> R.string.business_3_name
        4 -> R.string.business_4_name
        5 -> R.string.business_5_name
        6 -> R.string.business_6_name
        7 -> R.string.business_7_name
        8 -> R.string.business_8_name
        9 -> R.string.business_9_name
        10 -> R.string.business_10_name
        11 -> R.string.business_11_name
        12 -> R.string.business_12_name
        13 -> R.string.business_13_name
        else -> null
    }
    return if (res != null) stringResource(res) else business.name
}

@Composable
internal fun managerTitle(manager: Manager): String {
    val res = when (manager.businessId) {
        0 -> R.string.manager_0_title
        1 -> R.string.manager_1_title
        2 -> R.string.manager_2_title
        3 -> R.string.manager_3_title
        4 -> R.string.manager_4_title
        5 -> R.string.manager_5_title
        6 -> R.string.manager_6_title
        7 -> R.string.manager_7_title
        8 -> R.string.manager_8_title
        9 -> R.string.manager_9_title
        10 -> R.string.manager_10_title
        11 -> R.string.manager_11_title
        12 -> R.string.manager_12_title
        13 -> R.string.manager_13_title
        else -> null
    }
    return if (res != null) stringResource(res) else manager.title
}

@Composable
internal fun missionTitle(mission: Mission): String {
    val res = when (mission.id) {
        "tap_50" -> R.string.goal_mission_tap_50
        "buy_25" -> R.string.goal_mission_buy_25
        "earn_100k" -> R.string.goal_mission_earn_100k
        "tap_500" -> R.string.goal_mission_tap_500
        "buy_100" -> R.string.goal_mission_buy_100
        "hired_3" -> R.string.goal_mission_hired_3
        "levels_100" -> R.string.goal_mission_levels_100
        "prestige_1" -> R.string.goal_mission_prestige_1
        "earn_1m" -> R.string.goal_mission_earn_1m
        "tap_5000" -> R.string.goal_mission_tap_5000
        "era_industrial" -> R.string.goal_mission_era_industrial
        "buy_500" -> R.string.goal_mission_buy_500
        "hired_8" -> R.string.goal_mission_hired_8
        "prestige_10" -> R.string.goal_mission_prestige_10
        "earn_1b" -> R.string.goal_mission_earn_1b
        "era_planetary" -> R.string.goal_mission_era_planetary
        "buy_5000" -> R.string.goal_mission_buy_5000
        "earn_1t" -> R.string.goal_mission_earn_1t
        "era_galactic" -> R.string.goal_mission_era_galactic
        "tap_50000" -> R.string.goal_mission_tap_50000
        else -> null
    }
    return if (res != null) stringResource(res) else mission.title
}

@Composable
internal fun achievementTitle(achievement: Achievement): String {
    val res = when (achievement.id) {
        "first" -> R.string.goal_achievement_first_title
        "tap_500" -> R.string.goal_achievement_tap_500_title
        "buy_100" -> R.string.goal_achievement_buy_100_title
        "million" -> R.string.goal_achievement_million_title
        "century" -> R.string.goal_achievement_century_title
        "manager_1" -> R.string.goal_achievement_manager_1_title
        "reborn" -> R.string.goal_achievement_reborn_title
        "tap_5000" -> R.string.goal_achievement_tap_5000_title
        "buy_1000" -> R.string.goal_achievement_buy_1000_title
        "managers_5" -> R.string.goal_achievement_managers_5_title
        "levels_1000" -> R.string.goal_achievement_levels_1000_title
        "prestige_10" -> R.string.goal_achievement_prestige_10_title
        "streak_14" -> R.string.goal_achievement_streak_14_title
        "era_planetary" -> R.string.goal_achievement_era_planetary_title
        "tap_50000" -> R.string.goal_achievement_tap_50000_title
        "buy_10000" -> R.string.goal_achievement_buy_10000_title
        "prestige_50" -> R.string.goal_achievement_prestige_50_title
        "streak_30" -> R.string.goal_achievement_streak_30_title
        "era_galactic" -> R.string.goal_achievement_era_galactic_title
        "all_managers" -> R.string.goal_achievement_all_managers_title
        "dynasty_5" -> R.string.goal_achievement_dynasty_5_title
        "dynasty_10" -> R.string.goal_achievement_dynasty_10_title
        "dynasty_20" -> R.string.goal_achievement_dynasty_20_title
        "dynasty_30" -> R.string.goal_achievement_dynasty_30_title
        "dynasty_45" -> R.string.goal_achievement_dynasty_45_title
        "dynasty_60" -> R.string.goal_achievement_dynasty_60_title
        "prestige_250" -> R.string.goal_achievement_prestige_250_title
        "streak_90" -> R.string.goal_achievement_streak_90_title
        "beyond_everything" -> R.string.goal_achievement_beyond_everything_title
        else -> null
    }
    return if (res != null) stringResource(res) else achievement.title
}

@Composable
internal fun achievementDescription(achievement: Achievement): String {
    val res = when (achievement.id) {
        "first" -> R.string.goal_achievement_first_desc
        "tap_500" -> R.string.goal_achievement_tap_500_desc
        "buy_100" -> R.string.goal_achievement_buy_100_desc
        "million" -> R.string.goal_achievement_million_desc
        "century" -> R.string.goal_achievement_century_desc
        "manager_1" -> R.string.goal_achievement_manager_1_desc
        "reborn" -> R.string.goal_achievement_reborn_desc
        "tap_5000" -> R.string.goal_achievement_tap_5000_desc
        "buy_1000" -> R.string.goal_achievement_buy_1000_desc
        "managers_5" -> R.string.goal_achievement_managers_5_desc
        "levels_1000" -> R.string.goal_achievement_levels_1000_desc
        "prestige_10" -> R.string.goal_achievement_prestige_10_desc
        "streak_14" -> R.string.goal_achievement_streak_14_desc
        "era_planetary" -> R.string.goal_achievement_era_planetary_desc
        "tap_50000" -> R.string.goal_achievement_tap_50000_desc
        "buy_10000" -> R.string.goal_achievement_buy_10000_desc
        "prestige_50" -> R.string.goal_achievement_prestige_50_desc
        "streak_30" -> R.string.goal_achievement_streak_30_desc
        "era_galactic" -> R.string.goal_achievement_era_galactic_desc
        "all_managers" -> R.string.goal_achievement_all_managers_desc
        "dynasty_5" -> R.string.goal_achievement_dynasty_5_desc
        "dynasty_10" -> R.string.goal_achievement_dynasty_10_desc
        "dynasty_20" -> R.string.goal_achievement_dynasty_20_desc
        "dynasty_30" -> R.string.goal_achievement_dynasty_30_desc
        "dynasty_45" -> R.string.goal_achievement_dynasty_45_desc
        "dynasty_60" -> R.string.goal_achievement_dynasty_60_desc
        "prestige_250" -> R.string.goal_achievement_prestige_250_desc
        "streak_90" -> R.string.goal_achievement_streak_90_desc
        "beyond_everything" -> R.string.goal_achievement_beyond_everything_desc
        else -> null
    }
    return if (res != null) stringResource(res) else achievement.description
}

@Composable
internal fun challengeTitle(challenge: TimedChallenge): String {
    if (":v5-" in challenge.id) {
        val id = challenge.id.substringAfter(":v5-").substringBefore("-").toInt()
        return campaignText(ObjectiveEngine.fr[id],ObjectiveEngine.en[id])
    }
    if (":rotation-" in challenge.id) {
        return when (challenge.id.substringAfter(":rotation-").substringBefore("-")) {
            "0" -> stringResource(R.string.goal_challenge_tap_title)
            "1" -> stringResource(R.string.goal_challenge_scale_title)
            "2" -> stringResource(R.string.goal_challenge_wealth_title)
            "3" -> stringResource(R.string.goal_challenge_ascend_title)
            "4" -> campaignText("Orbes dorés", "Golden orbs")
            else -> campaignText("Coffres de palier", "Milestone chests")
        }
    }
    val res = when (challenge.id.substringAfterLast(':')) {
        "tap" -> R.string.goal_challenge_tap_title
        "scale" -> R.string.goal_challenge_scale_title
        "wealth" -> R.string.goal_challenge_wealth_title
        "ascend" -> R.string.goal_challenge_ascend_title
        else -> null
    }
    return if (res != null) stringResource(res) else challenge.title
}

@Composable
internal fun challengeDescription(challenge: TimedChallenge): String {
    if (":v5-" in challenge.id) return campaignText("Cette semaine","This week") + " · ${challenge.target.toInt()}"
    if (":rotation-" in challenge.id) {
        val target = if (challenge.metric == ChallengeMetric.LIFETIME_CASH)
            EmpireNumberFormat.money(challenge.target) else challenge.target.toLong().toString()
        val label = when (challenge.id.substringAfter(":rotation-").substringBefore("-")) {
            "0" -> campaignText("Touches", "Taps")
            "1" -> campaignText("Niveaux achetés", "Levels purchased")
            "2" -> campaignText("Capital de la partie", "Run capital")
            "3" -> "Ascensions"
            "4" -> campaignText("Orbes collectés", "Orbs claimed")
            else -> campaignText("Coffres ouverts", "Chests opened")
        }
        return "$label · $target"
    }
    val res = when (challenge.id.substringAfterLast(':')) {
        "tap" -> R.string.goal_challenge_tap_desc
        "scale" -> R.string.goal_challenge_scale_desc
        "wealth" -> R.string.goal_challenge_wealth_desc
        "ascend" -> R.string.goal_challenge_ascend_desc
        else -> null
    }
    return if (res != null) stringResource(res) else challenge.description
}
