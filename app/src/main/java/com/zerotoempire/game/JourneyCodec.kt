package com.zerotoempire.game

import org.json.JSONArray
import org.json.JSONObject

internal object JourneyCodec {
    fun encode(j: Journey): JSONObject {
        val e = j.fleet
        val data = JSONObject().put("mastery",JSONArray(j.mastery.ranks)).put("tree",JSONArray(j.tree.ranks))
            .put("guide",j.guide).put("saveWonder",j.saveWonder).put("saveLevel",j.saveLevel)
            .put("slots",JSONArray(j.slotNames)).put("daily",JSONArray(j.daily)).put("weekly",JSONArray(j.weekly))
            .put("dailySet",j.dailySet).put("weekSet",j.weekSet).put("receipts",JSONArray(j.receipts)).put("clock",j.clock)
            .put("fleet",JSONObject().put("stages",e.stages).put("launches",e.launches)
                .put("stock",JSONArray(e.supplies)).put("yield",e.lastYield).put("destination",e.destination).put("gear",e.gear.name).put("explore",e.exploration)
                .put("start",e.started).put("end",e.end).put("sped",e.spedDay).put("last",e.lastFind)
                .put("relics",JSONArray(e.collection.relics)).put("shards",e.collection.shards))
        j.report?.let { p ->
            data.put("return",JSONObject().put("id",p.id).put("cash",p.reward.cash).put("match",p.match)
                .put("elapsed",p.reward.elapsedSeconds).put("paid",p.reward.paidSeconds)
                .put("shares",JSONArray(p.byBusiness)).put("missed",p.missed).put("extra",p.extra))
        }
        return data
    }

    fun decode(data: JSONObject?, cycles: Int, steps: Int): Journey {
        if (data == null) return Journey()
        fun array(name: String) = data.optJSONArray(name) ?: JSONArray()
        fun counters(name: String) = List(9) { array(name).optLong(it).coerceIn(0,1000000000L) }
        var available = cycles.coerceIn(0,9)
        val tree = List(3) { array("tree").optInt(it).coerceIn(0,minOf(3,available)).also { n -> available -= n } }
        val e = data.optJSONObject("fleet") ?: JSONObject()
        val relics = e.optJSONArray("relics") ?: JSONArray()
        val started = e.optLong("start").coerceIn(0,Long.MAX_VALUE - 86400000)
        val end = e.optLong("end").takeIf { started > 0 && it in started..(started + 86400000) } ?: 0L
        val stages = e.optInt("stages").coerceIn(0,54)
        val report = data.optJSONObject("return")?.let { p ->
            fun value(key: String) = EconomyMath.finite(p.optDouble(key,0.0))
            val elapsed = p.optLong("elapsed").coerceIn(0,1000000000000L)
            val reward = OfflineReward(elapsed,p.optLong("paid").coerceIn(0,elapsed),value("cash"))
            val shares = p.optJSONArray("shares")
            if (!reward.eligible || p.optLong("id") <= 0) null else ReturnPlan(p.getLong("id"),reward,
                minOf(value("match"),reward.cash),List(14) { EconomyMath.finite(shares?.optDouble(it,0.0) ?: 0.0) },
                value("missed"),value("extra"))
        }
        return Journey(
            mastery = BusinessMastery(List(14) { array("mastery").optInt(it).coerceIn(0,5) }),
            tree = TranscendenceTree(tree), report = report, guide = data.optInt("guide").coerceIn(0,63),
            saveWonder = data.optBoolean("saveWonder"), saveLevel = data.optInt("saveLevel").coerceAtLeast(0),
            slotNames = List(3) { array("slots").optString(it,"").take(22) },
            daily = counters("daily"), weekly = counters("weekly"), clock = data.optLong("clock").coerceAtLeast(0),
            dailySet = data.optInt("dailySet",-1).coerceIn(-1,4095), weekSet = data.optInt("weekSet",-1).coerceIn(-1,65535),
            receipts = List(minOf(16,array("receipts").length())) { array("receipts").optString(it).take(100) },
            fleet = if (steps < 30) ExpeditionState() else ExpeditionState(stages,
                e.optLong("launches").coerceIn(stages.toLong(),1000000000L),
                if (stages < 54 && end > 0) stages / 18 else e.optInt("destination").coerceIn(0,2),
                Gear.entries.find { it.name == e.optString("gear") } ?: Gear.ENGINE, e.optBoolean("explore"),
                started,end,e.optLong("sped",-1),CollectionState(
                    List(minOf(36,relics.length())) { relics.optInt(it,-1) }.filter { it in 0..35 }.toSet(),
                    e.optInt("shards").coerceIn(0,1000000)),e.optInt("last",-1).coerceIn(-1,35),
                List(3) { (e.optJSONArray("stock")?.optInt(it) ?: 0).coerceIn(if (it == 0) -3 else 0,if (it == 2) 4 else 3) },
                e.optInt("yield").coerceIn(0,13))
        )
    }
}
