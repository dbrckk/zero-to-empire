package com.zerotoempire.game

import org.json.JSONArray
import org.json.JSONObject

internal object CampaignCodec {
    private fun automation(j: JSONObject) = Automation(j.optBoolean("chests"),
        j.optInt("reserve").coerceIn(0,75), j.optBoolean("hire"),
        Strategy.entries.find { it.name == j.optString("strategy") } ?: Strategy.BALANCED,
        j.optInt("excluded") and 16383)

    private fun encodeConfig(a: Automation) = JSONObject().put("chests",a.chests)
        .put("hire",a.hire).put("reserve",a.reserve).put("strategy",a.strategy.name).put("excluded",a.excluded)

    fun encode(c: Campaign) = with(c) {
        JSONObject().put("journey",JourneyCodec.encode(journey)).put("specialization", specialty.name).put("steps", steps).put("cycles", cycles)
            .put("history", JSONArray(history)).put("day", day).put("taps", taps).put("levels", levels)
            .put("orbs", orbs).put("tier", tier).put("collected", collected).put("doubled", doubled)
            .put("sponsored", sponsored).put("credit", credit).put("config", encodeConfig(config()))
            .put("savingFor",savingFor).put("savingManager",savingManager)
            .put("slots",JSONArray(slots.map { it?.let(::encodeConfig) ?: JSONObject.NULL }))
            .put("style",style).put("quality", quality.name).put("weekRank", weekRank)
            .put("weeklyOrbs", weeklyOrbs).put("weeklyChests", weeklyChests).put("bestStreak", bestStreak)
    }

    fun read(raw: String?) = runCatching { decode(JSONObject(raw ?: "{}")) }.getOrDefault(Campaign())

    fun decode(j: JSONObject): Campaign {
        val meta = j.optJSONObject("meta")
        val dynasty = meta?.optString("dynasty")?.takeIf { it.isNotBlank() }?.let { raw ->
            runCatching { JSONObject(raw) }.getOrNull()
        }
        val config = automation((dynasty ?: j).optJSONObject("config") ?: j)
        val slots = (dynasty ?: j).optJSONArray("slots")
        val history = j.optJSONArray("history") ?: JSONArray()
        return Campaign(
            journey = JourneyCodec.decode(j.optJSONObject("journey"),j.optInt("cycles"),j.optInt("steps")),
            specialty = Specialty.entries.find { it.name == j.optString("specialization") } ?: Specialty.NONE,
            steps = j.optInt("steps").coerceIn(0,30), cycles = j.optInt("cycles").coerceAtLeast(0),
            history = (0 until minOf(history.length(),5)).map { EconomyMath.finite(history.optDouble(it)) },
            day = j.optLong("day",-1), taps = j.optLong("taps").coerceAtLeast(0),
            levels = j.optLong("levels").coerceAtLeast(0), orbs = j.optInt("orbs").coerceIn(0,1000000),
            tier = j.optInt("tier").coerceIn(1,4), collected = j.optInt("collected").coerceIn(0,7),
            doubled = j.optLong("doubled",-1), sponsored = j.optLong("sponsored",-1),
            credit = j.optInt("credit").coerceIn(0,100), chests = config.chests,
            reserve = config.reserve, hire = config.hire, strategy = config.strategy, excluded = config.excluded,
            slots = List(3) { slots?.optJSONObject(it)?.let(::automation) },
            savingFor = j.optInt("savingFor",-1).coerceIn(-1,13), savingManager = j.optBoolean("savingManager"),
            style = (dynasty ?: j).optInt("style").coerceIn(0,3),
            quality = GraphicsQuality.entries.find { it.name == j.optString("quality") } ?: GraphicsQuality.AUTO,
            weekRank = (dynasty ?: j).optInt("weekRank").coerceIn(0,60),
            weeklyOrbs = j.optInt("weeklyOrbs").coerceIn(0,1000000),
            weeklyChests = j.optInt("weeklyChests").coerceIn(0,1000000),
            bestStreak = (meta ?: j).optInt("bestStreak").coerceAtLeast(0)
        )
    }
}
