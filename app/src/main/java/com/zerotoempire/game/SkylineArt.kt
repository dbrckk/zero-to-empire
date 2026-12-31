package com.zerotoempire.game

/** Original miniature architecture. All local coordinates use a 120 × 120 artboard. */
internal interface SkylineInk {
    fun polygon(rgb: Int, vararg xy: Int)
    fun oval(rgb: Int, x: Int, y: Int, rx: Int, ry: Int)
    fun box(rgb: Int,x: Int,y: Int,w: Int,h: Int) = polygon(rgb,x,y,x+w,y,x+w,y+h,x,y+h)
    fun jewel(rgb: Int,x: Int,y: Int,r: Int) = polygon(rgb,x,y-r,x+r,y,x,y+r,x-r,y)
}

internal val landmarkTints = intArrayOf(0xffc04b,0x68dfff,0xff8167,0xb08aff,0xff9254,0x68f6e5,0x55ebb0,0xffad6e,0xc799ff)
internal fun SkylineInk.landmark(kind: Int, stage: Int) {
    val ink = 0x0b1638
    val lit = 0xfff6cd
    val steel = 0x3c578a
    val shade = 0x1c2e58
    val rim = 0x8db6de
    val tint = landmarkTints[kind]
    fun tower(x: Int,w: Int,y: Int) {
        box(ink,x-2,y-2,w+4,98-y)
        box(steel,x,y,w,94-y)
        box(shade,x+w/2,y,w/2,94-y)
        box(rim,x,y,2,94-y)
        for (i in y+5..87 step 7) box(tint,x+4,i,w-8,3)
        box(tint,x,y,w,2)
    }
    fun ring(x: Int,y: Int,r: Int,inkColor: Int) {
        oval(ink,x,y,r+2,r+2)
        oval(inkColor,x,y,r,r)
        oval(shade,x,y,r-4,r-4)
    }
    polygon(ink,4,91,60,78,116,91,116,103,60,116,4,103)
    polygon(steel,4,91,60,78,116,91,60,105)
    polygon(shade,60,105,116,91,116,100,60,113)
    polygon(if (stage > 0) tint else steel,7,96,60,109,113,96,113,99,60,112,7,99)
    if (stage == 0) return
    box(ink,18,80,84,16)
    box(steel,20,82,80,10)
    box(tint,20,88,80,3)
    repeat(5) { box(shade,26+it*15,83,9,4) }
    if (stage == 1) return
    when (kind) {
        0 -> {
            box(ink,20,50,80,33)
            box(0x9d542c,23,53,74,28)
            for (x in listOf(22,36,76,90)) {
                box(0xda8131,x,41,9,42)
                box(lit,x+1,41,3,40)
                box(tint,x-2,78,13,5)
            }
            if (stage >= 3) {
                ring(60,66,15,tint)
                jewel(tint,60,66,8)
                box(lit,59,61,2,10)
            }
            if (stage >= 4) {
                polygon(ink,6,43,60,13,114,43,108,49,12,49)
                polygon(tint,10,42,60,17,110,42)
                polygon(0x9a4d28,26,38,60,22,94,38)
                box(lit,14,42,92,3)
            }
            if (stage >= 5) {
                jewel(lit,60,30,7)
                polygon(tint,43,17,39,4,53,11,60,1,67,11,81,4,77,17)
                for (i in 0..2) box(lit,47-i*4,88+4*i,26+i*8,2)
            }
        }
        1 -> {
            tower(18,22,57)
            tower(80,22,57)
            if (stage >= 3) tower(42,36,30)
            if (stage >= 4) for (x in listOf(29,91,60)) {
                val y = if (x==60) 6 else 31
                box(rim,x-1,y,3,25)
                jewel(tint,x,y,5)
            }
            if (stage >= 5) {
                oval(ink,60,37,35,10)
                oval(tint,60,36,34,8)
                oval(shade,60,34,29,6)
                oval(lit,60,31,20,3)
                for (x in 32..89 step 9) box(ink,x,39,3,5)
            }
        }
        2,3 -> {
            for (x in listOf(22,80)) tower(x,18,63)
            if (stage >= 3) {
                ring(60,49,35,steel)
                ring(60,49,29,tint)
            }
            if (stage >= 4) {
                if (kind == 2) {
                    oval(0xff522d,60,49,20,20)
                    oval(0xffaf35,59,47,16,16)
                    oval(lit,58,46,10,10)
                    for (x in listOf(16,87)) polygon(rim,x,67,x+4,29,x+15,58,x+9,81)
                } else {
                    repeat(5) { i ->
                        oval(if (i%2==0) 0x7450e5 else 0x351e78,60+i,49-i,23-i*4,23-i*4)
                    }
                    jewel(lit,65,44,6)
                }
            }
            if (stage >= 5) {
                for (p in listOf(60 to 14,25 to 49,95 to 49,60 to 84)) {
                    jewel(ink,p.first,p.second,10)
                    jewel(tint,p.first,p.second,7)
                    jewel(lit,p.first,p.second,3)
                }
                if (kind==3) for (x in listOf(6,102)) polygon(tint,x,83,x+6,10,x+12,83)
                else polygon(tint,13,39,3,19,35,33,60,10,85,33,117,19,107,39,83,38,60,18,37,38)
            }
        }
        4 -> {
            tower(21,78,64)
            if (stage >= 3) {
                tower(24,16,34)
                tower(80,16,24)
                box(0x983f2e,42,55,36,34)
                oval(tint,60,68,16,15)
                box(tint,44,68,32,20)
            }
            if (stage >= 4) {
                polygon(0xff5934,38,54,30,39,51,39,48,17,61,30,74,7,71,41,91,39,80,54)
                polygon(lit,46,52,61,36,73,52)
                box(ink,48,68,24,17)
                box(lit,52,72,16,13)
            }
            if (stage >= 5) {
                for (i in 0..4) box(if (i%2==0) lit else tint,52-i*2,83+i*4,16+i*4,4)
                polygon(steel,34,39,87,39,76,48,71,57,51,57,45,47)
                box(lit,33,38,55,3)
            }
        }
        5 -> {
            polygon(steel,11,47,47,77,73,77,109,47,91,86,29,86)
            if (stage >= 3) ring(60,44,31,tint)
            if (stage >= 4) {
                oval(0x6549cb,60,44,25,25)
                oval(0x29bade,55,39,18,18)
                jewel(tint,60,44,20)
                jewel(lit,60,44,11)
            }
            if (stage >= 5) {
                polygon(lit,6,52,49,46,109,23,114,32,69,50,9,58)
                polygon(tint,12,54,61,46,109,28,66,50)
                for (x in listOf(9,24,95,111)) jewel(lit,x,11+x%17,4)
                jewel(lit,60,8,7)
            }
        }
        6 -> {
            polygon(steel,46,88,60,21,74,88)
            for (x in listOf(30,60,90)) {
                val y = if (x == 60) 24 else 52
                polygon(ink,x-27,y,x+27,y,x,y+34)
                oval(tint,x,y,26,7)
                oval(0x269574,x,y-6,17,12)
                jewel(lit,x,y-13,6)
                box(0x7deaff,x-4,y+5,4,52-y/2)
            }
        }
        7 -> {
            tower(20,18,42)
            tower(82,18,42)
            ring(60,47,37,tint)
            ring(60,47,20,rim)
            repeat(8) { i -> box(tint,57,14+i*9,6,5) }
            jewel(lit,60,47,11)
        }
        8 -> {
            repeat(3) { i ->
                val x = 26+34*i
                val y = if (i==1) 3 else 32
                polygon(tint,x,y,x+15,58,x,83,x-15,58)
                polygon(0x6341aa,x,y,x,83,x-15,58)
                jewel(lit,x,52,5)
            }
            oval(lit,60,87,34,2)
        }
    }
}
