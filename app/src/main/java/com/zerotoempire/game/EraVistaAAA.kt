package com.zerotoempire.game

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun EraVistaAAA(eraIndex: Int, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val reduced = MotionQuality.reducedMotion(context)
    val lowPower = MotionQuality.lowPowerMode(context)
    val clock = LocalCityClock.current

    Canvas(modifier) {
        val drift = when {
            reduced || clock == null -> .22f
            else -> {
                val period = if (lowPower) 2600f else 1600f
                (clock.smoothFrame.value % period) / period
            }
        }
        val w = size.width
        val h = size.height
        val era = eraIndex.coerceIn(0, 10)
        val atmosphere = eraAtmosphere(era)
        drawRect(
            Brush.verticalGradient(
                listOf(atmosphere.skyTop, atmosphere.skyMid, atmosphere.skyBottom)
            )
        )
        drawStarfield(w, h, if (lowPower) 18 else 32, drift)
        drawAtmosphericDepth(w, h, era, drift, lowPower)
        when (era) {
            0 -> drawStreetEra(w, h, drift)
            1 -> drawIndustrialEra(w, h, drift)
            2 -> drawDigitalEra(w, h, drift)
            3 -> drawMegacityEra(w, h, drift)
            4 -> drawLunarEra(w, h, drift)
            5 -> drawMarsEra(w, h, drift)
            6 -> drawDysonEra(w, h, drift, lowPower)
            7 -> drawGalacticEra(w, h, drift, lowPower)
            8 -> drawIntergalacticEra(w, h, drift, lowPower)
            9 -> drawRealityEra(w, h, drift, lowPower)
            else -> drawTranscendentEra(w, h, drift, lowPower)
        }
    }
}

private fun DrawScope.drawAtmosphericDepth(w: Float, h: Float, era: Int, drift: Float, lowPower: Boolean) {
    val accent = eraAtmosphere(era).accent
    val secondary = when {
        era <= 1 -> Color(0xFF6EEBFF)
        era <= 5 -> EmpireArtPalette.Violet
        era <= 8 -> EmpireArtPalette.Cyan
        else -> Color(0xFFC68BFF)
    }
    val farX = w * (.18f + drift * .22f)
    val nearX = w * (.82f - drift * .14f)
    drawCircle(
        Brush.radialGradient(
            listOf(accent.copy(alpha = if (lowPower) .055f else .085f), Color.Transparent),
            Offset(farX, h * .25f),
            w * .42f
        ),
        w * .42f,
        Offset(farX, h * .25f)
    )
    if (!lowPower) {
        drawCircle(
            Brush.radialGradient(
                listOf(secondary.copy(alpha = .055f), Color.Transparent),
                Offset(nearX, h * .54f),
                w * .34f
            ),
            w * .34f,
            Offset(nearX, h * .54f)
        )
    }
    drawRect(
        Brush.verticalGradient(
            listOf(Color.Transparent, accent.copy(alpha = if (lowPower) .035f else .055f), Color.Transparent),
            startY = h * .54f,
            endY = h * .94f
        ),
        topLeft = Offset(0f, h * .50f),
        size = Size(w, h * .48f)
    )
    val horizonY = h * (.78f + sin(drift * 2f * PI.toFloat()) * .008f)
    drawLine(accent.copy(alpha = if (lowPower) .10f else .16f), Offset(0f, horizonY), Offset(w, horizonY), if (lowPower) 1f else 1.5f)
    if (era >= 6 && !lowPower) {
        drawArc(
            secondary.copy(alpha = .12f),
            198f,
            144f,
            false,
            Offset(w * .12f, h * .20f),
            Size(w * .76f, h * .52f),
            style = Stroke(1.4f)
        )
    }
}

private fun DrawScope.drawStarfield(w:Float,h:Float,count:Int,drift:Float){repeat(count){i->val x=w*((i*37%101)/100f);val y=h*((i*61%97)/100f);val r=if(i%7==0)2.1f else 1f;drawCircle(Color.White.copy(alpha=.24f+(i%4)*.12f),r,Offset((x+w*.03f*drift*(i%3)).mod(w),y))}}
private fun DrawScope.drawStreetEra(w: Float, h: Float, d: Float) {
    val gold = EmpireArtPalette.Gold
    val ember = Color(0xFFFF9F5A)
    val base = h * .82f
    val sun = Offset(w * .28f, h * .34f)
    drawCircle(
        Brush.radialGradient(listOf(ember.copy(alpha = .20f), gold.copy(alpha = .08f), Color.Transparent), sun, h * .30f),
        h * .30f, sun,
    )
    drawCircle(gold.copy(alpha = .20f), h * .085f, sun)
    drawCircle(gold.copy(alpha = .11f), h * .15f, sun, style = Stroke(1.5f))
    // Distant blocks silhouette.
    repeat(10) { i ->
        val bw = w * (.07f + (i % 3) * .014f)
        val bh = h * (.11f + (i % 5) * .032f)
        val x = w * (-.02f + i * .105f)
        drawRect(Color(0xCC142130), Offset(x, base - bh), Size(bw, bh))
        repeat(2) { j ->
            drawCircle(gold.copy(alpha = .52f), 1.5f, Offset(x + bw * (.35f + j * .28f), base - bh * .58f + j * h * .02f))
        }
    }
    // Nearer storefronts with warm windows.
    repeat(7) { i ->
        val bw = w * .095f
        val bh = h * (.17f + (i % 4) * .042f)
        val x = w * (.03f + i * .14f)
        drawRoundRect(Color(0xFF182536), Offset(x, base - bh), Size(bw, bh))
        drawRect(gold.copy(alpha = .55f), Offset(x + bw * .14f, base - bh * .62f), Size(bw * .72f, h * .012f))
        repeat(3) { j ->
            drawCircle(
                if (j == 1) Color(0xFFFFE3A6) else gold.copy(alpha = .72f),
                1.7f, Offset(x + bw * (.22f + j * .27f), base - bh * .42f),
            )
        }
    }
    drawLine(gold.copy(alpha = .38f), Offset(0f, base), Offset(w, base), 2.5f)
    drawLine(Color.White.copy(alpha = .05f), Offset(0f, base + 2.5f), Offset(w, base + 2.5f), 1f)
}
private fun DrawScope.drawIndustrialEra(w: Float, h: Float, d: Float) {
    val orange = Color(0xFFFF9B55)
    val gold = Color(0xFFFFD68A)
    val base = h * .84f
    val sun = Offset(w * .50f, h * .235f)
    drawCircle(
        Brush.radialGradient(
            listOf(gold.copy(alpha = .34f), orange.copy(alpha = .18f), Color.Transparent),
            sun, h * .32f,
        ),
        h * .32f, sun,
    )
    drawCircle(Color(0xFFFFD08A).copy(alpha = .90f), h * .078f, sun)
    drawCircle(gold.copy(alpha = .28f), h * .062f, sun)
    drawCircle(gold.copy(alpha = .20f), h * .13f, sun, style = Stroke(1.4f))
    drawCircle(gold.copy(alpha = .10f), h * .20f, sun, style = Stroke(1f))
    // Far factory skyline.
    repeat(9) { i ->
        val bw = w * (.07f + (i % 3) * .018f)
        val bh = h * (.16f + (i % 4) * .038f)
        val x = w * (-.01f + i * .125f)
        drawRect(Color(0xC017202B), Offset(x, base - bh), Size(bw, bh))
        drawRect(orange.copy(alpha = .25f), Offset(x + bw * .15f, base - bh * .72f), Size(bw * .65f, h * .012f))
    }
    // Smokestacks with slow drifting plumes.
    repeat(3) { i ->
        val x = w * (.20f + i * .28f)
        val stackH = h * (.20f + (i % 2) * .05f)
        val top = base - h * .22f - stackH
        drawRect(Color(0xFF2A333D), Offset(x, top), Size(w * .022f, stackH))
        drawRect(orange.copy(alpha = .55f), Offset(x - w * .004f, top + stackH * .16f), Size(w * .03f, h * .015f))
        repeat(3) { j ->
            val drift = if (j == 0) 0f else ((d * .6f + j * .28f) % 1f) * w * .055f
            drawCircle(
                Color(0xFFD9E2EA).copy(alpha = .055f - j * .012f),
                h * (.032f + j * .018f),
                Offset(x + w * .011f + drift, top - h * (.02f + j * .038f)),
            )
        }
    }
    // Foreground industrial blocks with lit bays.
    repeat(5) { i ->
        val x = w * (.06f + i * .185f)
        val bh = h * (.24f + (i % 3) * .065f)
        drawRect(Color(0xFF222B35), Offset(x, base - bh), Size(w * .14f, bh))
        drawRect(Color(0xFF333B45), Offset(x + w * .028f, base - bh - h * .06f), Size(w * .075f, h * .06f))
        repeat(3) { j ->
            drawRect(
                if (j == 1) gold.copy(alpha = .62f) else orange.copy(alpha = .40f),
                Offset(x + w * .022f + j * w * .038f, base - bh * .66f),
                Size(w * .026f, h * .026f),
            )
        }
        drawLine(orange.copy(alpha = .32f), Offset(x, base - bh * .78f), Offset(x + w * .14f, base - bh * .78f), 1.4f)
    }
    // Distant crane gantry.
    val craneX = w * .48f
    drawLine(Color(0xFF303B47), Offset(craneX, base - h * .30f), Offset(craneX, base - h * .63f), 3f)
    drawLine(Color(0xFF303B47), Offset(craneX - w * .012f, base - h * .61f), Offset(craneX + w * .17f, base - h * .58f), 3f)
    drawLine(Color(0xFF303B47), Offset(craneX + w * .13f, base - h * .585f), Offset(craneX + w * .13f, base - h * .45f), 1.4f)
    drawCircle(gold.copy(alpha = .5f), 2f, Offset(craneX + w * .17f, base - h * .58f))
    drawLine(orange.copy(alpha = .42f), Offset(0f, base), Offset(w, base), 2.5f)
    // Warm street haze above the ground line.
    drawRect(
        Brush.verticalGradient(listOf(Color.Transparent, orange.copy(alpha = .08f)), startY = base - h * .12f, endY = base),
        topLeft = Offset(0f, base - h * .12f),
        size = Size(w, h * .12f),
    )
}
private fun DrawScope.drawDigitalEra(w:Float,h:Float,d:Float){val cyan=EmpireArtPalette.Cyan;repeat(9){i->val x=w*(.06f+i*.105f);val bh=h*(.20f+(i%5)*.055f);drawRect(Color(0xFF10243A),Offset(x,h*.79f-bh),Size(w*.075f,bh));drawLine(cyan.copy(alpha=.42f),Offset(x+w*.012f,h*.76f-bh),Offset(x+w*.06f,h*.76f-bh),2f)};repeat(5){i->val y=h*(.2f+i*.105f);drawLine(cyan.copy(alpha=.18f),Offset(0f,y),Offset(w,y+w*.01f*d),1f)};drawCircle(cyan.copy(alpha=.12f),h*.24f,Offset(w*(.25f+.45f*d),h*.34f))}
private fun DrawScope.drawMegacityEra(w:Float,h:Float,d:Float){val violet=EmpireArtPalette.Violet;val base=h*.84f;repeat(12){i->val x=w*(.02f+i*.082f);val bh=h*(.20f+(i*7%6)*.07f);drawRect(Color(0xFF151D31),Offset(x,base-bh),Size(w*.062f,bh));repeat(3){j->drawCircle(if((i+j)%2==0)violet else EmpireArtPalette.Cyan,1.5f,Offset(x+w*.031f,base-bh+h*(.05f+j*.065f)))}};drawArc(violet.copy(alpha=.42f),190f,160f,false,Offset(w*.17f,h*.18f),Size(w*.66f,h*.54f),style=Stroke(3f))}
private fun DrawScope.drawLunarEra(w:Float,h:Float,d:Float){val cyan=Color(0xFFEAF6FF);drawCircle(Color(0xFFB9C8D7),h*.23f,Offset(w*.73f,h*.36f));drawCircle(Color(0xFF8C99A8),h*.045f,Offset(w*.68f,h*.30f));val base=h*.82f;drawArc(cyan.copy(alpha=.55f),180f,180f,false,Offset(w*.10f,h*.46f),Size(w*.35f,h*.31f),style=Stroke(3f));repeat(5){i->drawLine(Color(0xFF9FB0C0),Offset(w*(.16f+i*.055f),h*.62f),Offset(w*(.16f+i*.055f),base),2f)};drawLine(cyan.copy(alpha=.5f),Offset(0f,base),Offset(w,base),2f)}
private fun DrawScope.drawMarsEra(w:Float,h:Float,d:Float){val red=EmpireArtPalette.Red;drawCircle(Color(0xFFB34235),h*.24f,Offset(w*.76f,h*.37f));drawCircle(Color(0xFF7A2E28),h*.05f,Offset(w*.68f,h*.32f));val base=h*.83f;repeat(4){i->val x=w*(.10f+i*.19f);drawRoundRect(Color(0xFF3B2929),Offset(x,h*.57f),Size(w*.13f,h*.18f));drawArc(red,180f,180f,false,Offset(x-w*.01f,h*.48f),Size(w*.15f,h*.18f),style=Stroke(3f));drawCircle(red.copy(alpha=.7f),2f,Offset(x+w*.065f,h*.64f))};drawLine(red.copy(alpha=.4f),Offset(0f,base),Offset(w,base),3f)}
private fun DrawScope.drawDysonEra(w:Float,h:Float,d:Float,low:Boolean){val gold=EmpireArtPalette.GoldHot;val c=Offset(w*.5f,h*.45f);drawCircle(Brush.radialGradient(listOf(Color.White,gold,Color.Transparent),c,h*.22f),h*.22f,c);repeat(if(low)3 else 5){r->drawCircle(gold.copy(alpha=.68f-r*.1f),h*(.24f+r*.035f),c,style=Stroke(2.5f))};repeat(if(low)6 else 12){i->val a=d*2f*PI.toFloat()+i*2f*PI.toFloat()/(if(low)6 else 12);drawCircle(Color.White,2.2f,Offset(c.x+cos(a)*w*.32f,c.y+sin(a)*h*.25f))}}
private fun DrawScope.drawGalacticEra(w:Float,h:Float,d:Float,low:Boolean){val violet=EmpireArtPalette.Violet;val c=Offset(w*.5f,h*.46f);repeat(if(low)3 else 6){i->drawArc(violet.copy(alpha=.18f+i*.07f),d*360f+i*35f,210f,false,Offset(c.x-w*(.15f+i*.035f),c.y-h*(.10f+i*.025f)),Size(w*(.30f+i*.07f),h*(.20f+i*.05f)),style=Stroke(2f))};drawCircle(Color.White,h*.045f,c);repeat(if(low)4 else 9){i->val a=i*2f*PI.toFloat()/(if(low)4 else 9)-d;drawCircle(if(i%2==0)EmpireArtPalette.Cyan else violet,2.4f,Offset(c.x+cos(a)*w*.37f,c.y+sin(a)*h*.27f))}}
private fun DrawScope.drawIntergalacticEra(w:Float,h:Float,d:Float,low:Boolean){val cyan=EmpireArtPalette.Cyan;val mag=EmpireArtPalette.Magenta;val c=Offset(w*.5f,h*.45f);drawCircle(cyan.copy(alpha=.10f),h*.27f,c);drawCircle(cyan,h*.20f,c,style=Stroke(3.5f));drawCircle(mag,h*.13f,c,style=Stroke(2.5f));repeat(if(low)4 else 8){i->val a=d*2f*PI.toFloat()+i*PI.toFloat()/4f;drawLine(color=if(i%2==0)cyan else mag,start=Offset(c.x+cos(a)*w*.12f,c.y+sin(a)*h*.09f),end=Offset(c.x+cos(a)*w*.32f,c.y+sin(a)*h*.25f),strokeWidth=2f)};drawCircle(Color.White,h*.045f,c)}
private fun DrawScope.drawRealityEra(w:Float,h:Float,d:Float,low:Boolean){val pink=Color(0xFFFF68D8);val cyan=Color(0xFF6EEBFF);val c=Offset(w*.5f,h*.45f);repeat(4){r->val rx=w*(.12f+r*.06f);val ry=h*(.08f+r*.035f);drawArc(if(r%2==0)pink else cyan,d*360f*(if(r%2==0)1 else -1)+r*45f,255f,false,Offset(c.x-rx,c.y-ry),Size(rx*2,ry*2),style=Stroke(3f-r*.3f))};drawCircle(Color.White,h*.055f,c);val p=Path().apply{moveTo(c.x,h*.12f);lineTo(w*.78f,c.y);lineTo(c.x,h*.78f);lineTo(w*.22f,c.y);close()};drawPath(p,pink.copy(alpha=.24f),style=Stroke(2f))}
private fun DrawScope.drawTranscendentEra(w:Float,h:Float,d:Float,low:Boolean){val gold=Color(0xFFFFE36E);val violet=Color(0xFFC68BFF);val c=Offset(w*.5f,h*.45f);drawCircle(Brush.radialGradient(listOf(Color.White,gold.copy(alpha=.9f),violet.copy(alpha=.25f),Color.Transparent),c,h*.26f),h*.26f,c);repeat(3){r->drawCircle(if(r%2==0)gold else violet,h*(.15f+r*.07f),c,style=Stroke(3f-r*.45f))};repeat(if(low)6 else 12){i->val a=d*2f*PI.toFloat()+i*2f*PI.toFloat()/(if(low)6 else 12);drawLine(color=if(i%2==0)gold else violet,start=Offset(c.x+cos(a)*w*.11f,c.y+sin(a)*h*.08f),end=Offset(c.x+cos(a)*w*.34f,c.y+sin(a)*h*.27f),strokeWidth=2.4f)};drawCircle(Color.White,h*.05f,c)}