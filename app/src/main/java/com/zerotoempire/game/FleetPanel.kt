package com.zerotoempire.game

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlin.math.*

private val worlds = listOf("Asterra","Ferrum","Nébulis")
private val tints = listOf(Color(0xff46eebe),Color(0xffffa361),Color(0xffbe94ff))

@Composable
private fun WorldMap(e: ExpeditionState, world: Int) {
    val tint = tints[world]
    Surface(shape = RoundedCornerShape(22.dp),color = EmpireColors.DeepSpace) {
        val reduced = MotionQuality.reducedMotion(LocalContext.current)
        val completed = (e.sectors - world * 6).coerceIn(0, 6)
        val routeSummary = campaignText("Secteurs conquis", "Sectors conquered") + " $completed/6"
        Box(Modifier.fillMaxWidth().height(176.dp).semantics { contentDescription = routeSummary }) {
            Crossfade(world, animationSpec = tween(if (reduced) 0 else 800), label = "destination") { planet ->
                Image(painterResource(CityArt.planets[planet]), null,
                    Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
            Canvas(Modifier.fillMaxSize()) {
                drawRect(Brush.verticalGradient(listOf(Color.Transparent, EmpireColors.Void.copy(.94f))))
                var last = Offset.Zero
                repeat(6) { i ->
                    val sector = world * 6 + i
                    val progress = (e.stages - sector * 3).coerceIn(0, 3)
                    val point = Offset(size.width * (.09f + i * .164f), size.height * (.76f + .085f * sin(i * 2f)))
                    val ink = when {
                        progress == 3 -> tint
                        e.sectors == sector -> EmpireColors.Gold
                        else -> EmpireColors.TextSecondary
                    }
                    if (i > 0) drawLine(ink, last, point, 2.dp.toPx())
                    val radius = 11.dp.toPx()
                    drawCircle(EmpireColors.Void, radius, point)
                    drawCircle(ink, radius, point, style = Stroke(1.dp.toPx()))
                    repeat(3) { step ->
                        drawCircle(if (step < progress) ink else EmpireColors.TrackEmpty,
                            2.dp.toPx(), point + Offset((step - 1) * 5.dp.toPx(), 0f))
                    }
                    if (progress == 3) {
                        val base = point - Offset(0f, radius + 3.dp.toPx())
                        repeat(i % 3 + 1) { k ->
                            val foot = base + Offset((k - (i % 3) / 2f) * 6.dp.toPx(), 0f)
                            val top = foot - Offset(0f, (10 + (i + k) % 4 * 3).dp.toPx())
                            drawLine(ink, foot, top, 2.dp.toPx())
                            when (world) {
                                0 -> drawCircle(ink, 5.dp.toPx(), top)
                                1 -> drawRect(ink, top - Offset(3.dp.toPx(), 0f),
                                    androidx.compose.ui.geometry.Size(6.dp.toPx(), 9.dp.toPx()))
                                else -> drawLine(ink, top, top - Offset(3.dp.toPx(), 6.dp.toPx()), 4.dp.toPx())
                            }
                        }
                    }
                    last = point
                }
            }
            if (e.conquered > world) Image(painterResource(CityArt.emblems[11 + world]), null,
                Modifier.align(Alignment.TopEnd).padding(6.dp).size(82.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FleetPanel(vm: GameViewModel, s: GameState, onEmpireSummary: () -> Unit) {
    val c = s.campaign
    val rewardInProgress by vm.rewardedInProgress.collectAsStateWithLifecycle()
    val e = c.journey.fleet
    var inspect by remember { mutableIntStateOf(-1) }
    var collectedFrom by remember { mutableStateOf<ExpeditionState?>(null) }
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
    Text("${worlds[world]} · ${e.stages}/54", modifier = Modifier.semantics { heading() },
        fontWeight = FontWeight.Black, color = tints[world])
    WorldMap(e,world)
    if (c.isComplete) EmpireSummaryAction(onEmpireSummary)
    val bonuses = campaignText("Revenus +5 %|Recrutement −5 %|Hors ligne +1 h","Income +5%|Hiring −5%|Offline +1 h").split('|')
    worlds.forEachIndexed { index, name ->
        Text((if (e.conquered > index) "✓ " else "◇ ") + name + " · " + bonuses[index])
    }
    if (c.steps < 30) {
        Text(campaignText("Termine tes six merveilles pour ouvrir le port spatial.","Finish six wonders to open the spaceport."))
        EmpireGoldButton(campaignText("Voir les merveilles","View wonders"),{ vm.showDynasty(2) })
        return
    }
    val sector = if (e.stages < 54) names[e.sectors] else campaignText("Collecte de reliques", "Relic survey")
    if (e.stages < 54) Text("$sector · ${e.stages % 3 + 1}/3", fontWeight = FontWeight.Bold)
    else if (!e.active) {
        Text(campaignText("Retourner sur une colonie","Revisit a colony"))
        FlowRow {
            worlds.forEachIndexed { i, name ->
                TextButton(onClick = { replay = i },
                    modifier = Modifier.heightIn(min = 48.dp).semantics { selected = replay == i }) {
                    Text(name, color = tints[i])
                }
            }
        }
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
        val duration = ExpeditionEngine.hours(e.exploration, e.gear)
        Text("$sector · $duration h · ${equipment[e.gear.ordinal]}")
        LinearProgressIndicator(progress = { ((now-e.started).toFloat()/(e.end-e.started).coerceAtLeast(1)).coerceIn(0f,1f) },
            modifier = Modifier.fillMaxWidth(),color = tints[world])
        if (e.ready(now)) {
            EmpireGoldButton(campaignText("Découvrir les trouvailles","Reveal discoveries"), {
                collectedFrom = e
                vm.collectExpedition()
            })
        } else {
            Text("◷ " + shortTime((e.end - now + 999)/1000))
            if (e.spedDay < today && e.end - now >= 2*ExpeditionEngine.HOUR)
                TextButton(enabled = rewardInProgress == null, onClick = { vm.requestCampaignVideo(RewardPlacement.EXPEDITION) }) {
                    Text(campaignText("▶ Vidéo · avancer de 2 h","▶ Video · skip 2 hours"))
                }
        }
    } else {
        val duration = ExpeditionEngine.hours(explore, gear)
        val route = if (explore) campaignText("Exploration", "Explore") else campaignText("Rapide", "Fast")
        TextButton(onClick = { explore = !explore }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(campaignText("Trajet", "Route") + " · $route · $duration h")
        }
        Gear.entries.forEach { g ->
            TextButton(onClick = { gear = g },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics { selected = gear == g }) {
                Text((if (gear == g) "● " else "○ ") + equipment[g.ordinal])
            }
        }
        EmpireGoldButton(campaignText("Lancer", "Launch") + " · $sector · $duration h",
            { vm.launchExpedition(explore, gear, replay) }, Modifier.fillMaxWidth().heightIn(min = 48.dp))
    }
    HorizontalDivider()
    Text(campaignText("Musée","Museum") + " · ${e.collection.relics.size}/36   ◈ ${e.collection.shards}",color = EmpireColors.GoldBright)
    val material = campaignText("Graine|Cristal|Éclat|Prisme|Fossile|Orbe|Sceau|Galet|Clé|Rune|Boussole|Couronne",
        "Seed|Crystal|Shard|Prism|Fossil|Orb|Seal|Stone|Key|Rune|Compass|Crown").split('|')
    val previous = collectedFrom
    val isDiscovery = previous != null && !e.active && e.launches == previous.launches && e.lastFind >= 0
    val finalConquest = isDiscovery && previous.stages == 53 && c.isComplete
    val selected = if (isDiscovery) e.lastFind else inspect
    if (selected in CityArt.relics.indices) {
        val planet = selected / 12
        val found = selected in e.collection.relics
        val close = {
            inspect = -1
            collectedFrom = null
        }
        val reduced = MotionQuality.reducedMotion(LocalContext.current)
        val reveal = remember(selected) { Animatable(if (reduced) 1f else 0f) }
        LaunchedEffect(selected, reduced) {
            if (reduced) reveal.snapTo(1f) else reveal.animateTo(1f, tween(650))
        }
        AlertDialog(onDismissRequest = close, containerColor = EmpireColors.DeepSpace,
            title = { Text(material[selected % 12] + " · " + worlds[planet],
                fontFamily = EmpireTitleFont, color = tints[planet]) },
            text = {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Image(painterResource(CityArt.relics[selected]), null,
                        Modifier.size(144.dp).graphicsLayer {
                            alpha = reveal.value
                            scaleX = .76f + .24f * reveal.value
                            scaleY = scaleX
                        }.clip(RoundedCornerShape(24.dp)))
                    if (isDiscovery) {
                        val duplicate = selected in previous.collection.relics
                        val result = if (duplicate) campaignText("Doublon", "Duplicate")
                            else campaignText("Nouvelle relique", "New relic")
                        Text("$result · +${e.lastYield} ◈", color = EmpireColors.GoldBright)
                        if (e.conquered > previous.conquered) {
                            Text(worlds[planet] + " · " + bonuses[planet], color = tints[planet])
                        } else if (e.sectors > previous.sectors) {
                            Text(campaignText("Secteur conquis", "Sector conquered") + " · " + names[previous.sectors])
                        }
                    } else if (!found) {
                        Text(campaignText("Coût de l’échange", "Exchange cost") + " · 5 ◈")
                    }
                    Text("${worlds[planet]} · ${e.collection.relics.count { it / 12 == planet }}/12")
                }
            },
            confirmButton = {
                if (finalConquest) {
                    TextButton(onClick = {
                        close()
                        onEmpireSummary()
                    }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(campaignText("Voir le bilan de l’empire", "View empire summary"))
                    }
                } else if (found) {
                    TextButton(onClick = close, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(campaignText("Continuer", "Continue"))
                    }
                } else {
                    TextButton(enabled = planet <= e.conquered && e.collection.shards >= 5,
                        onClick = {
                            vm.changeJourney { j ->
                                val fleet = j.fleet
                                j.copy(fleet = fleet.copy(collection = fleet.collection.exchange(selected,fleet.conquered)))
                            }
                        }) { Text(campaignText("Échanger","Exchange") + " · 5 ◈") }
                }
            },
            dismissButton = {
                if (finalConquest || !found) TextButton(onClick = close, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(if (finalConquest) campaignText("Continuer", "Continue") else campaignText("Annuler", "Cancel"))
                }
            })
    }
    if (e.lastFind >= 0) Row(verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(CityArt.relics[e.lastFind]), null,
            Modifier.size(64.dp).clip(RoundedCornerShape(14.dp)))
        Spacer(Modifier.width(10.dp))
        Text("✦ ${material[e.lastFind%12]} · ${worlds[e.lastFind/12]}   +${e.lastYield} ◈")
    }
    Text(campaignText("Décors","Decorations") + " · ${e.sectors}/18")
    names.take(e.sectors).chunked(3).forEach { Text(it.joinToString("  •  ")) }
    Text(campaignText("Un doublon vaut 2 fragments. Échange 5 fragments contre un objet manquant.",
        "Duplicates yield 2 shards. Trade 5 shards for a missing item."))
    var collectionWorld by remember(world) { mutableIntStateOf(world) }
    FlowRow {
        worlds.forEachIndexed { index, name ->
            val owned = e.collection.relics.count { it / 12 == index }
            TextButton(onClick = { collectionWorld = index },
                modifier = Modifier.heightIn(min = 48.dp).semantics { this.selected = collectionWorld == index }) {
                Text("$name · $owned/12", color = tints[index])
            }
        }
    }
    val i = collectionWorld
    if (i > e.conquered) {
        Text(campaignText("Colonie encore inaccessible", "Colony still locked"))
    } else {
        material.chunked(2).forEachIndexed { row,pair ->
            Row {
                pair.forEachIndexed { col, label ->
                    val id = i*12 + row*2 + col
                    val found = id in e.collection.relics
                    val collectionStatus = if (found) campaignText("Trouvée", "Discovered") else campaignText("Manquante", "Missing")
                    TextButton(modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        .semantics { stateDescription = collectionStatus },
                        onClick = { inspect = id }) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Image(painterResource(CityArt.relics[id]), null,
                                Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)),
                                colorFilter = if (found) null else androidx.compose.ui.graphics.ColorFilter.tint(EmpireColors.TextSecondary,
                                    androidx.compose.ui.graphics.BlendMode.Modulate))
                            Text(if (found) "✓ $label" else "$label · 5 ◈", color = if (found) tints[i] else EmpireColors.TextSecondary)
                        }
                    }
                }
            }
        }
    }
}
