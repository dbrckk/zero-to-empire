package com.zerotoempire.game

import java.time.LocalDate

/** Persist the selection for the entire period, including across prestige. */
object ObjectiveEngine {
    val en = listOf("Taps","Golden orbs","Active seconds","Managed seconds","Daily drops","Levels purchased",
        "Managed levels","Bulk purchases","Chests","Managers hired","Businesses opened","Boosted seconds")
    val fr = listOf("Touches","Orbes dorés","Secondes actives","Secondes automatisées","Cadeaux du jour","Niveaux achetés",
        "Niveaux gérés","Achats groupés","Coffres","Gérants recrutés","Commerces ouverts","Secondes sous bonus")
    private val targets = listOf(20,1,45,30,1,10,5,1,1,1,1,25)
    private val icons = listOf("☝","✦","◷","⚙","◆","↗","⚙","×","▣","★","⌂","⚡")

    fun selection(s: GameState, date: LocalDate, weekly: Boolean): Int {
        val n = if (weekly) Math.floorDiv(date.toEpochDay()+3,7L) else date.toEpochDay()
        val pool = (0 until if (weekly) 10 else 12).filter { i ->
            when (i) {
                3 -> s.hiredManagerIds.isNotEmpty()
                6 -> s.hiredManagerIds.isNotEmpty() && s.empireLevel < 10
                5,7,8 -> s.empireLevel < 10
                9 -> s.hiredManagerIds.size < 10 && s.empireLevel < 8
                10 -> s.businesses.count { it.level > 0 } < 8
                11 -> s.boostEndsAtMillis > 0 && s.empireLevel < 7
                else -> true
            }
        }
        // Guarantee one active goal. Rotate its position so all ten weekly models can use all four tiers.
        val active = pool.filter { it < 4 }
        val start = active[Math.floorMod(n,active.size.toLong()).toInt()]
        val rest = pool - start
        return (0 until if (weekly) 4 else 3).fold(0) { word, slot ->
            val offset = if (weekly) (slot + Math.floorMod(Math.floorDiv(n, 9L), 4L).toInt()) % 4 else slot
            val id = if (offset == 0) start else rest[Math.floorMod(n + offset,rest.size.toLong()).toInt()]
            word or (id shl (4*slot))
        }
    }

    private fun progress(c: Campaign, meta: PlayerMeta, weekly: Boolean): List<Long> {
        val counters = if (weekly) c.journey.weekly else c.journey.daily
        return listOf(meta.totalTaps - (if (weekly) meta.challengeWeekTapBase else c.taps),
            (if (weekly) c.weeklyOrbs else c.orbs).toLong(),counters[5],counters[8],counters[6],
            meta.totalPurchases - (if (weekly) meta.challengeWeekPurchaseBase else c.levels),
            counters[4],counters[2],counters[3],counters[0],counters[1],counters[7])
    }

    fun daily(c: Campaign, meta: PlayerMeta): List<DailyMission> {
        val values = progress(c,meta,false)
        return List(3) { slot ->
            val id = ((c.journey.dailySet shr (4*slot)) and 15).coerceAtMost(11)
            val target = targets[id] * if (id in listOf(4,8,9,10)) 1 else c.tier
            DailyMission(icons[id],values[id],target,4+2*slot,id)
        }
    }

    fun weekly(c: Campaign, meta: PlayerMeta): List<TimedChallenge> {
        val values = progress(c,meta,true)
        val base = listOf(80,2,120,90,1,30,10,3,2,1)
        return List(4) { slot ->
            val id = ((c.journey.weekSet shr (4*slot)) and 15).coerceAtMost(9)
            val key = "${meta.challengeWeekKey}:v5-$id-$slot"
            val target = base[id] * (slot+1) * if (id == 4 || id == 9) 1 else 1 + c.weekRank / 30
            TimedChallenge(key,en[id],en[id],if (id == 0) ChallengeMetric.TAPS else ChallengeMetric.PURCHASES,
                target.toDouble(),20 + 10*slot,values[id].toDouble(),key in meta.claimedChallengeIds)
        }
    }
}
