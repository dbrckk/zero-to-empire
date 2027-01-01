package com.zerotoempire.game

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.*

private fun paint(rgb: Int) = Color(rgb or 0xff000000.toInt())

private class Monument(kind: Int, stage: Int) : SkylineInk {
    private val layers = mutableListOf<Pair<Color,Path>>()
    init { landmark(kind,stage) }
    override fun polygon(rgb: Int,vararg xy: Int) {
        val path = Path()
        path.moveTo(xy[0].toFloat(),xy[1].toFloat())
        for (i in 2 until xy.size step 2) path.lineTo(xy[i].toFloat(),xy[i+1].toFloat())
        path.close()
        layers.add(paint(rgb) to path)
    }
    override fun oval(rgb: Int,x: Int,y: Int,rx: Int,ry: Int) {
        val path = Path()
        path.addOval(androidx.compose.ui.geometry.Rect((x-rx).toFloat(),(y-ry).toFloat(),(x+rx).toFloat(),(y+ry).toFloat()))
        layers.add(paint(rgb) to path)
    }
    fun draw(scope: DrawScope,x: Float,y: Float,width: Float) = with(scope) {
        translate(x-width/2,y-width) {
            scale(width/120f,width/120f,Offset.Zero) {
                layers.forEach { (color,path) -> drawPath(path,color) }
            }
        }
    }
}

@Composable
internal fun MonumentStrip(steps: Int,stages: Int,modifier: Modifier,clock: CityWorldClock? = null) {
    val unlocked = stages/18
    val reduced = MotionQuality.reducedMotion(LocalContext.current)
    val icons = remember(steps,unlocked) {
        List(6+unlocked) { i -> Monument(i,if (i>=6) 5 else (steps - 5*i).coerceIn(0,5)) }
    }
    val completed = List(6 + unlocked) { index ->
        if (index >= 6 || steps >= (index + 1) * 5)
            androidx.compose.ui.graphics.ImageBitmap.imageResource(CityArt.emblems[5 + index])
        else null
    }
    Canvas(modifier) {
        val t = if (reduced) 0f else (clock?.smoothFrame?.value ?: 0f) * .11f
        val slot = size.width/icons.size
        val w = minOf(slot*.99f,size.height*.94f)
        icons.forEachIndexed { index, icon ->
            val x = slot*(index+.5f)
            val color = paint(landmarkTints[index])
            val y = size.height*.90f
            if (index >= 6 || steps > index*5) {
                val center = Offset(x,y-w*.5f)
                drawCircle(Brush.radialGradient(listOf(color.copy(.32f),Color.Transparent),center,w*.65f),w*.65f,center)
            }
            val finished = completed[index]
            if (finished == null) {
                icon.draw(this, x, y, w)
            } else {
                val side = w.toInt().coerceAtLeast(1)
                drawImage(finished, dstOffset = androidx.compose.ui.unit.IntOffset((x - w / 2).toInt(), (y - w).toInt()),
                    dstSize = androidx.compose.ui.unit.IntSize(side, side))
            }
            if (index >= 6 || steps >= (index+1)*5) {
                val star = Offset(x+w*.28f,y-w*.8f)
                val d = w*(.06f + .022f*sin(t+index))
                drawLine(Color.White,star-Offset(d,0f),star+Offset(d,0f),w*.016f)
                drawLine(color,star-Offset(0f,d),star+Offset(0f,d),w*.016f)
            }
        }
        // Three independent sets of six sector lights along the city's rail.
        repeat(stages / 3) { i ->
            val x = size.width*(i+.5f)/18f
            val h = w * if (i%2 == 0) .08f else .05f
            val color = paint(landmarkTints[6+i/6])
            drawLine(color,Offset(x,size.height),Offset(x,size.height-h),2f)
            drawCircle(color,w*.027f,Offset(x,size.height-h))
        }
    }
}

@Composable
internal fun Panorama(c: Campaign,labels: List<String>) {
    var focus by remember(c.steps) { mutableIntStateOf((c.steps / 5).coerceAtMost(5)) }
    var preview by remember(focus, c.steps) {
        mutableIntStateOf(if (focus >= 6) 5 else (c.steps - 5 * focus + 1).coerceIn(1, 5))
    }
    val count = 6+c.journey.fleet.conquered
    val title = labels.getOrNull(focus) ?: listOf("Asterra","Ferrum","Nébulis")[focus-6]
    val icon = remember(focus,preview) { Monument(focus,preview) }
    val unlocked = focus>=6 || c.steps >= focus*5+preview
    val tint = paint(landmarkTints[focus])
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(EmpireColors.DeepSpace),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { focus = (focus+count-1)%count }) { Text("◀") }
            Text(title,Modifier.weight(1f),color = tint)
            TextButton(onClick = { focus = (focus+1)%count }) { Text("▶") }
        }
        val desc = campaignText("Construction","Construction") + " $preview/5 · $title"
        Box(Modifier.fillMaxWidth().height(180.dp).semantics { contentDescription = desc },
            contentAlignment = Alignment.Center) {
            androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(
                if (focus < 6) CityArt.horizons[5+focus] else CityArt.planets[focus-6]), null,
                Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop, alpha = .35f)
            if (preview == 5) {
                androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(CityArt.emblems[5 + focus]),
                    null, Modifier.fillMaxHeight().padding(6.dp))
            } else Canvas(Modifier.fillMaxSize()) {
            drawRect(Brush.radialGradient(listOf(tint.copy(.28f),Color.Transparent),center,size.height*.78f))
            repeat(28) { k ->
                drawCircle(tint.copy(.55f),1.2.dp.toPx(),Offset(size.width*(k*31%53)/53f,size.height*(k*23%37)/37f))
            }
            icon.draw(this,center.x,size.height,size.height)
            }
        }
        if (focus < 6) {
            Text(if (unlocked) campaignText("Construit","Built") else campaignText("Aperçu","Preview"),color = tint)
            Row { repeat(5) { i ->
                TextButton(onClick = { preview = i+1 },modifier = Modifier.weight(1f)) {
                    Text(if (preview == i+1) "◆ ${i+1}" else "${i+1}",color = if (preview == i+1) tint else Color.White)
                }
            } }
        }
        MonumentStrip(c.steps,c.journey.fleet.stages,Modifier.fillMaxWidth().height(76.dp))
    }
}

@Composable
internal fun CityPulse(era: Int,prosperity: Float,clock: CityWorldClock) {
    val context = LocalContext.current
    val reduced = MotionQuality.reducedMotion(context)
    val density = MotionQuality.particleBudget(context,2+era)
    val transition = remember(era) { mutableStateOf(false) }
    LaunchedEffect(era) { transition.value = true }
    val reveal = animateFloatAsState(if (transition.value) 1f else 0f,tween(if (reduced) 0 else 700),label = "era")
    Canvas(Modifier.fillMaxSize()) {
        val phase = if (reduced) 0f else clock.smoothFrame.value
        val line = size.height*.43f
        val tint = paint(landmarkTints[era%9])
        if (era >= 3) drawLine(tint.copy(.46f),Offset(0f,line),Offset(size.width,line),1.dp.toPx())
        repeat(density) { i ->
            val x = size.width*((phase/(210f-6*era)+i*.371f)%1f)
            val y = if (era < 4) line - 2.dp.toPx() else line - size.height*(.03f+.06f*(i%3)+.014f*sin(i+phase*.08f))
            val w = (4 + 4*prosperity).dp.toPx()
            drawLine(tint.copy(.35f),Offset(x-w*(1+era*.22f),y),Offset(x,y),2f)
            drawOval(if (i%2==0) tint else EmpireColors.Gold,Offset(x,y-w*.33f),Size(w,w*.5f))
            drawCircle(Color.White,w*.14f,Offset(x+w,y))
        }
        if (!reduced && reveal.value < 1f) drawRect(tint.copy(.14f*(1f-reveal.value)))
    }
}
