package com.zerotoempire.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import kotlinx.coroutines.delay
import kotlin.math.*

private val worlds = listOf("Asterra","Ferrum","Nébulis")
private val tints = listOf(Color(0xff46eebe),Color(0xffffa361),Color(0xffbe94ff))

@Composable
private fun WorldMap(e: ExpeditionState, world: Int) {
    val tint = tints[world]
    Surface(shape = RoundedCornerShape(22.dp),color = EmpireColors.DeepSpace) {
        Canvas(Modifier.fillMaxWidth().height(170.dp)) {
            val r = size.minDimension * .30f
            val p = Offset(size.width * .28f,size.height * .48f)
            drawRect(Brush.radialGradient(listOf(tint.copy(.20f),Color.Transparent),p,r*2.7f))
            repeat(80) {
                val point = Offset(size.width * ((it*41)%83)/83f,size.height * ((it*19)%89)/89f)
                drawCircle(Color.White.copy(.66f),if (it%7 == 0) 2.dp.toPx() else .65.dp.toPx(),point)
            }
            drawCircle(Brush.radialGradient(listOf(Color.White,tint,EmpireColors.Void),
                p - Offset(r*.45f,r*.5f),r*1.6f),r,p)
            drawCircle(tint.copy(.85f),r,p,style = Stroke(1.dp.toPx()))
            repeat(11) { k ->
                val y = (k-5)*r*.16f
                val width = sqrt(r*r-y*y)
                val d = sin(k*2f + world)*.35f
                drawLine(tint.copy(.35f),p + Offset(-width*.55f + width*d,y),
                    p + Offset(width*.55f + width*d,y),r*(.035f+.025f*(k%3)))
            }
            if (world != 0) drawOval(tint.copy(.63f),p - Offset(1.38f*r,r*.23f),
                androidx.compose.ui.geometry.Size(2.76f*r,.46f*r),style = Stroke(2.dp.toPx()))
            var last = p + Offset(r*.85f,-r*.55f)
            repeat(6) { i ->
                val node = Offset(size.width*(.54f+i*.077f),size.height*(.5f+.24f*sin(i*1.65f)))
                val done = e.sectors > world*6 + i
                val active = e.sectors == world*6 + i
                val ink = if (done) tint else if (active) EmpireColors.Gold else Color(0xff8795b9)
                drawLine(ink.copy(.58f),last,node,1.5.dp.toPx())
                drawCircle(EmpireColors.Void,8.dp.toPx(),node)
                drawCircle(ink,7.dp.toPx(),node,style = Stroke(1.5.dp.toPx()))
                if (done || active) drawCircle(ink,4.dp.toPx(),node)
                last = node
            }
        }
    }
}

@Composable
internal fun FleetPanel(vm: GameViewModel,s: GameState) {
    val c = s.campaign
    val e = c.journey.fleet
    val today = LocalDate.now().toEpochDay()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(e.end) {
        do {
            now = System.currentTimeMillis()
            delay(1000)
        } while (e.active && now < e.end)
    }
    var replay by remember { mutableIntStateOf(0) }
    var explore by remember { mutableStateOf(false) }
    var gear by remember { mutableStateOf(e.gear) }
    val world = if (e.active) e.destination else if (e.stages < 54) e.conquered else replay
    val names = campaignText("Canopée|Estuaire|Serres|Atolls|Cimes|Sanctuaire|Carrières|Fonderie|Faisceau|Rail orbital|Docks|Citadelle|Brumes|Anneaux|Couronne|Pulsar|Faille|Aurore",
        "Canopy|Estuary|Greenhouses|Atolls|Summits|Sanctuary|Quarries|Smelter|Beam|Orbital rail|Docks|Citadel|Mists|Rings|Corona|Pulsar|Rift|Aurora").split('|')
    Text("${worlds[world]}   ·   ${e.stages}/54",fontWeight = FontWeight.Black,color = tints[world])
    WorldMap(e,world)
    val bonuses = campaignText("Revenus +5 %|Recrutement −5 %|Hors ligne +1 h","Income +5%|Hiring −5%|Offline +1 h").split('|')
    worlds.forEachIndexed { index, name ->
        Text((if (e.conquered > index) "✓ " else "◇ ") + name + " · " + bonuses[index])
    }
    if (c.steps < 30) {
        Text(campaignText("Termine tes six merveilles pour ouvrir le port spatial.","Finish six wonders to open the spaceport."))
        EmpireGoldButton(campaignText("Voir les merveilles","View wonders"),{ vm.showDynasty(2) })
        return
    }
    if (e.stages < 54) Text("${names[e.sectors]} · ${e.stages%3+1}/3",fontWeight = FontWeight.Bold)
    else if (!e.active) {
        Text(campaignText("Retourner sur une colonie","Revisit a colony"))
        Row { worlds.forEachIndexed { i,name -> TextButton(onClick = { replay = i }) { Text(name,color = tints[i]) } } }
    }
    val equipment = campaignText("Moteur · −2 h|Soute · +2 fragments|Scanner · priorité aux objets manquants",
        "Engine · −2 h|Hold · +2 fragments|Scanner · prioritise missing artefacts").split('|')
    val stock = e.supplies[world]
    val (after,bonus) = ExpeditionEngine.supply(world,stock,if (e.active) e.exploration else explore)
    Text(when (world) {
        0 -> campaignText("Équilibre · alterne eau (rapide) et soleil (exploration) pour +3 ◈.",
            "Balance · alternate water (fast) and sunlight (explore) for +3 ◈.")
        1 -> campaignText("Minerai · accumule jusqu’à 3 cargaisons rapides. Explorer les vend pour 2 ◈ chacune.",
            "Ore · stack up to 3 fast loads. Explore sells them for 2 ◈ each.")
        else -> campaignText("Énergie · explorer charge 2 unités. Le trajet rapide utilise une charge pour +3 ◈.",
            "Energy · explore adds 2 charges. A fast trip uses one charge for +3 ◈.")
    })
    Text("$stock → $after    +$bonus ◈",color = tints[world])
    if (e.active) {
        Text(equipment[e.gear.ordinal])
        LinearProgressIndicator(progress = { ((now-e.started).toFloat()/(e.end-e.started).coerceAtLeast(1)).coerceIn(0f,1f) },
            modifier = Modifier.fillMaxWidth(),color = tints[world])
        if (e.ready(now)) {
            EmpireGoldButton(campaignText("Découvrir les trouvailles","Reveal discoveries"),vm::collectExpedition)
        } else {
            Text("◷ " + shortTime((e.end - now + 999)/1000))
            if (e.spedDay < today && e.end - now >= 2*ExpeditionEngine.HOUR)
                TextButton(onClick = { vm.requestCampaignVideo(RewardPlacement.EXPEDITION) }) {
                    Text(campaignText("▶ Vidéo · avancer de 2 h","▶ Video · skip 2 hours"))
                }
        }
    } else {
        TextButton(onClick = { explore = !explore }) {
            Text(if (explore) campaignText("Exploration · 24 h · 3 fragments","Explore · 24 h · 3 shards")
                else campaignText("Rapide · 16 h · 1 fragment","Fast · 16 h · 1 shard"))
        }
        Gear.entries.forEach { g ->
            TextButton(onClick = { gear = g }) { Text((if (gear == g) "● " else "○ ") + equipment[g.ordinal]) }
        }
        EmpireGoldButton(campaignText("Lancer","Launch") + " · ${ExpeditionEngine.hours(explore,gear)} h",
            { vm.launchExpedition(explore,gear,replay) })
    }
    HorizontalDivider()
    Text(campaignText("Musée","Museum") + " · ${e.collection.relics.size}/36   ◈ ${e.collection.shards}",color = EmpireColors.GoldBright)
    val material = campaignText("Graine|Cristal|Éclat|Prisme|Fossile|Orbe|Sceau|Galet|Clé|Rune|Boussole|Couronne",
        "Seed|Crystal|Shard|Prism|Fossil|Orb|Seal|Stone|Key|Rune|Compass|Crown").split('|')
    if (e.lastFind >= 0) Text("✦ ${material[e.lastFind%12]} · ${worlds[e.lastFind/12]}   +${e.lastYield} ◈")
    Text(campaignText("Décors","Decorations") + " · ${e.sectors}/18")
    names.take(e.sectors).chunked(3).forEach { Text(it.joinToString("  •  ")) }
    Text(campaignText("Un doublon vaut 2 fragments. Échange 5 fragments contre un objet manquant.",
        "Duplicates yield 2 shards. Trade 5 shards for a missing item."))
    worlds.forEachIndexed { i, name ->
        Text(name,color = tints[i],fontWeight = FontWeight.Bold)
        material.chunked(2).forEachIndexed { row,pair ->
            Row {
                pair.forEachIndexed { col, label ->
                    val id = i*12 + row*2 + col
                    val found = id in e.collection.relics
                    TextButton(modifier = Modifier.weight(1f),enabled = !found && i <= e.conquered && e.collection.shards >= 5,
                        onClick = { vm.changeJourney { j ->
                            j.copy(fleet = j.fleet.copy(collection = j.fleet.collection.exchange(id,j.fleet.conquered)))
                        } }) {
                        Text(if (found) "✓ $label" else "$label · 5 ◈",color = if (found) tints[i] else EmpireColors.TextSecondary)
                    }
                }
            }
        }
    }
}
