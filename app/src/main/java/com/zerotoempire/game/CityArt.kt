package com.zerotoempire.game

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp

@Composable
internal fun CityEmblem(index: Int, size: Dp) {
    Image(painterResource(CityArt.emblems[index]), null, Modifier.size(size))
}

@Composable
internal fun DynastyCrest(rank: Int, size: Dp) {
    val index = ((rank - 1) / 10).coerceIn(0, 5)
    Image(painterResource(CityArt.crests[index]), null,
        Modifier.size(size).clip(androidx.compose.foundation.shape.CircleShape))
}

internal object CityArt {
    val crests = intArrayOf(
        R.drawable.city_crest_0, R.drawable.city_crest_1, R.drawable.city_crest_2,
        R.drawable.city_crest_3, R.drawable.city_crest_4, R.drawable.city_crest_5
    )
    val portraits = intArrayOf(
        R.drawable.city_portraits_0,
        R.drawable.city_portraits_1,
        R.drawable.city_portraits_2,
        R.drawable.city_portraits_3,
        R.drawable.city_portraits_4,
        R.drawable.city_portraits_5,
        R.drawable.city_portraits_6,
        R.drawable.city_portraits_7,
        R.drawable.city_portraits_8,
        R.drawable.city_portraits_9,
        R.drawable.city_portraits_10,
        R.drawable.city_portraits_11,
        R.drawable.city_portraits_12,
        R.drawable.city_portraits_13,
    )
    val horizons = intArrayOf(
        R.drawable.city_horizons_0,
        R.drawable.city_horizons_1,
        R.drawable.city_horizons_2,
        R.drawable.city_horizons_3,
        R.drawable.city_horizons_4,
        R.drawable.city_horizons_5,
        R.drawable.city_horizons_6,
        R.drawable.city_horizons_7,
        R.drawable.city_horizons_8,
        R.drawable.city_horizons_9,
        R.drawable.city_horizons_10,
    )
    val planets = intArrayOf(
        R.drawable.city_planets_0,
        R.drawable.city_planets_1,
        R.drawable.city_planets_2,
    )
    val emblems = intArrayOf(
        R.drawable.city_emblems_0,
        R.drawable.city_emblems_1,
        R.drawable.city_emblems_2,
        R.drawable.city_emblems_3,
        R.drawable.city_emblems_4,
        R.drawable.city_emblems_5,
        R.drawable.city_emblems_6,
        R.drawable.city_emblems_7,
        R.drawable.city_emblems_8,
        R.drawable.city_emblems_9,
        R.drawable.city_emblems_10,
        R.drawable.city_emblems_11,
        R.drawable.city_emblems_12,
        R.drawable.city_emblems_13,
        R.drawable.city_emblems_14,
        R.drawable.city_emblems_15,
    )
    val relics = intArrayOf(
        R.drawable.city_relics_0,
        R.drawable.city_relics_1,
        R.drawable.city_relics_2,
        R.drawable.city_relics_3,
        R.drawable.city_relics_4,
        R.drawable.city_relics_5,
        R.drawable.city_relics_6,
        R.drawable.city_relics_7,
        R.drawable.city_relics_8,
        R.drawable.city_relics_9,
        R.drawable.city_relics_10,
        R.drawable.city_relics_11,
        R.drawable.city_relics_12,
        R.drawable.city_relics_13,
        R.drawable.city_relics_14,
        R.drawable.city_relics_15,
        R.drawable.city_relics_16,
        R.drawable.city_relics_17,
        R.drawable.city_relics_18,
        R.drawable.city_relics_19,
        R.drawable.city_relics_20,
        R.drawable.city_relics_21,
        R.drawable.city_relics_22,
        R.drawable.city_relics_23,
        R.drawable.city_relics_24,
        R.drawable.city_relics_25,
        R.drawable.city_relics_26,
        R.drawable.city_relics_27,
        R.drawable.city_relics_28,
        R.drawable.city_relics_29,
        R.drawable.city_relics_30,
        R.drawable.city_relics_31,
        R.drawable.city_relics_32,
        R.drawable.city_relics_33,
        R.drawable.city_relics_34,
        R.drawable.city_relics_35,
    )
}
