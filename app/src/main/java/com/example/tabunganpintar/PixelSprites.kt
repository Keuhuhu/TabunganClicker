package com.example.tabunganpintar

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.core.graphics.ColorUtils

// Generated from the sprite workshop (scratch script), then kept by hand. Every sprite is a grid of
// palette keys; '.' is transparent. See [PixelPalette] for the colors.

/** Shared pixel palette. '#', 'h' and 's' are not here: they follow a per-view accent color. */
internal object PixelPalette {
    fun color(key: Char): Int? = when (key) {
        '+' -> 0xFFF5FBFF.toInt()
        '*' -> 0xFFFFD55A.toInt()
        'g' -> 0xFF8B6725.toInt()
        'G' -> 0xFF4E3814.toInt()
        'y' -> 0xFFFFEFA0.toInt()
        'o' -> 0xFFE78A49.toInt()
        'O' -> 0xFF8F4A1E.toInt()
        'c' -> 0xFF62DDF2.toInt()
        'C' -> 0xFF1E6A7C.toInt()
        'v' -> 0xFFC49BFF.toInt()
        'V' -> 0xFF5B3D96.toInt()
        'n' -> 0xFF90E878.toInt()
        'N' -> 0xFF2F7A3A.toInt()
        'w' -> 0xFFF2E8D0.toInt()
        'm' -> 0xFF8A96A3.toInt()
        'k' -> 0xFF4A5664.toInt()
        'x' -> 0xFF0E1319.toInt()
        'b' -> 0xFF9A6640.toInt()
        'B' -> 0xFF5C3A22.toInt()
        'r' -> 0xFFE35A52.toInt()
        'R' -> 0xFF8A2430.toInt()
        'p' -> 0xFFF4A3BC.toInt()
        'P' -> 0xFFC86F8C.toInt()
        'L' -> 0xFFFFD3DF.toInt()
        'Q' -> 0xFFFFA9C1.toInt()
        'S' -> 0xFFEE84A4.toInt()
        'D' -> 0xFFB8567B.toInt()
        'K' -> 0xFF4A1F3A.toInt()
        'E' -> 0xFF24121F.toInt()
        'F' -> 0xFFFF6F96.toInt()
        'Z' -> 0xFFFF8FAE.toInt()
        'z' -> 0xFF8E3A5C.toInt()
        '7' -> 0xFFE35A52.toInt()
        else -> null
    }

    // Fixed art colors for things drawn the same in GELAP and TERANG (gacha machine, piggy bank): the
    // night palette's gold, gold_dark, gold_light, frame, red, orange and pixel_shadow (Praktek 7).
    val ART_GOLD = 0xFFFFD55A.toInt()
    val ART_GOLD_DARK = 0xFF8B6725.toInt()
    val ART_GOLD_LIGHT = 0xFFFFF1A4.toInt()
    val ART_CREAM = 0xFFF2E8D0.toInt()
    val ART_RED = 0xFFE35A52.toInt()
    val ART_ORANGE = 0xFFE78A49.toInt()
    val ART_SHADOW = 0xFF05090E.toInt()
    val ART_CABINET = 0xFF2A1219.toInt()

    fun mix(from: Int, to: Int, t: Float): Int = Color.rgb(
        (Color.red(from) + (Color.red(to) - Color.red(from)) * t).toInt(),
        (Color.green(from) + (Color.green(to) - Color.green(from)) * t).toInt(),
        (Color.blue(from) + (Color.blue(to) - Color.blue(from)) * t).toInt()
    )

    fun lighten(color: Int, t: Float): Int = mix(color, Color.WHITE, t)

    /**
     * Shadow under a key label, so it looks engraved in the [face]: a lighter tint below a dark label
     * (GELAP, key_ink is near black) or a darker one below a light label (TERANG, key_ink is white).
     */
    fun engrave(face: Int, label: Int): Int =
        if (ColorUtils.calculateLuminance(label) > 0.5) darken(face, 0.45f) else lighten(face, 0.45f)
    fun darken(color: Int, t: Float): Int = mix(color, Color.BLACK, t)

    /** Toward a dark grey of the same brightness: used for items the player cannot afford yet. */
    fun dim(color: Int, t: Float): Int {
        val luma = (Color.red(color) * 0.3f + Color.green(color) * 0.59f + Color.blue(color) * 0.11f).toInt()
        val grey = Color.rgb(luma * 45 / 100 + 18, luma * 45 / 100 + 24, luma * 45 / 100 + 32)
        return mix(color, grey, t)
    }
}

/** A pixel-art image as rows of palette keys. */
internal class PixelSprite(vararg rows: String) {
    val rows: List<String> = rows.toList()
    val width: Int = rows.maxOfOrNull { it.length } ?: 0
    val height: Int = rows.size

    /**
     * Draws the sprite with its top-left at ([left], [top]), each sprite pixel [cell] screen pixels wide.
     * [colorOf] maps a key to a color, or null to skip it. With [shadow] set, a hard one-cell shadow is
     * drawn down and to the right first.
     */
    inline fun draw(
        canvas: Canvas,
        paint: Paint,
        left: Float,
        top: Float,
        cell: Float,
        shadow: Int? = null,
        colorOf: (Char) -> Int? = PixelPalette::color
    ) {
        if (shadow != null) {
            paint.color = shadow
            forEachPixel { x, y, _ ->
                canvas.drawRect(left + (x + 1) * cell, top + (y + 1) * cell, left + (x + 2) * cell, top + (y + 2) * cell, paint)
            }
        }
        forEachPixel { x, y, key ->
            val color = colorOf(key) ?: return@forEachPixel
            paint.color = color
            canvas.drawRect(left + x * cell, top + y * cell, left + (x + 1) * cell, top + (y + 1) * cell, paint)
        }
    }

    inline fun forEachPixel(action: (x: Int, y: Int, key: Char) -> Unit) {
        for (y in rows.indices) {
            val row = rows[y]
            for (x in row.indices) {
                val key = row[x]
                if (key != '.') action(x, y, key)
            }
        }
    }
}

/** Sprites for the HUD, tab bar, buttons, badges, effects and the piggy bank. */
internal object Sprites {
    val COIN0 = PixelSprite(
        "..ggg..",
        ".g*yyg.",
        "g**y*yg",
        "g*g*y*g",
        "g**g**g",
        ".g***g.",
        "..ggg.."
    )
    val COIN1 = PixelSprite(
        ".ggg.",
        "g*yyg",
        "g*y*g",
        "gg*yg",
        "g*g*g",
        "g***g",
        ".ggg."
    )
    val COIN2 = PixelSprite(
        ".g.",
        "gyg",
        "g*g",
        "g*g",
        "g*g",
        "g*g",
        ".g."
    )
    val COIN3 = PixelSprite(
        "g",
        "y",
        "*",
        "*",
        "*",
        "*",
        "g"
    )
    val COIN_SMALL = PixelSprite(
        ".ggg.",
        "g*yyg",
        "g**yg",
        "g***g",
        ".ggg."
    )
    val CHECK = PixelSprite(
        "......n",
        ".....nN",
        "n...nN.",
        "Nn.nN..",
        ".NnN...",
        "..N...."
    )
    val CHEVRON_ON = PixelSprite(
        "**...",
        "***..",
        "****.",
        "*****",
        "****.",
        "***..",
        "**..."
    )
    val LOCK = PixelSprite(
        ".mmm.",
        "m...m",
        "m...m",
        "ggggg",
        "g*y*g",
        "g***g",
        "ggggg"
    )
    val CROWN = PixelSprite(
        "*..*..*",
        "**.*.**",
        "*******",
        "*r*c*r*",
        "*******",
        "ggggggg"
    )
    val PIN = PixelSprite(
        ".rrr.",
        "rr+rr",
        "rrrrr",
        ".rrr.",
        "..r..",
        "..R.."
    )
    val ARROW_UP = PixelSprite(
        "..n..",
        ".nnn.",
        "nnnnn",
        ".nnn.",
        ".nnn."
    )
    val STAR = PixelSprite(
        "...*...",
        "...*...",
        "..***..",
        "*******",
        ".*****.",
        "..*.*..",
        ".*...*."
    )
    val BOLT = PixelSprite(
        "...**",
        "..**.",
        ".****",
        "****.",
        "..**.",
        ".**..",
        "**..."
    )
    val TAB_MAIN = PixelSprite(
        "............",
        "......KK....",
        "..KKK.KQK...",
        ".KLLQKKQQK..",
        "KLLQQQQQQQK.",
        "KLQQQQQE+QZK",
        "KQQQQQQEEQZK",
        "KSQQQQQQFQZK",
        ".KSSSSSSSSK.",
        "..KSKKKKSK..",
        "..KDK..KDK..",
        "...K....K..."
    )
    val TAB_SHOP = PixelSprite(
        "............",
        ".rwrwrwrwrw.",
        "rwrwrwrwrwrw",
        "RwRwRwRwRwRw",
        ".k********k.",
        ".k*cc**bb*k.",
        ".k*c+**bb*k.",
        ".k*cc**bb*k.",
        ".k*****bg*k.",
        ".k*****bb*k.",
        "xxxxxxxxxxxx",
        "............"
    )
    val TAB_STATS = PixelSprite(
        "............",
        ".gy*****yg..",
        "g.y*****y.g.",
        "g.y**w**y.g.",
        ".gy*w***yg..",
        "..y*****y...",
        "...y***y....",
        "....g*g.....",
        ".....*......",
        "....g*g.....",
        "...bbbbb....",
        "...BBBBB...."
    )
    val TAB_GACHA = PixelSprite(
        "...xxxxxx...",
        ".xxrrrrrrxx.",
        ".xr+rrrrrrx.",
        "xr+rrrrrrrRx",
        "xrrrrxxrrrRx",
        "xxxxx++xxxxx",
        "xwwwx++xwwmx",
        "xwwwwxxwwwmx",
        ".xwwwwwwwmx.",
        ".xxwwwwmmxx.",
        "...xxxxxx...",
        "............"
    )
    val PIG_BODY = PixelSprite(
        "..................KK..........",
        "............KKK..KQQK.........",
        ".......KKKKKLLSKKQFQQK........",
        ".....KKLLKKKKSDSQQFFQSK.......",
        "....KLLLLLLLLQQQQQQQQQK.......",
        "...KLLLLLLLQQQQQQQQQQQQK......",
        ".KKLLLLLLQQQQQQQQQQQQQQQK.....",
        "KSKLLLQQQQQQQQQQQQQQQQQQKKK...",
        "SKSLQQQQQQQQQQQQQQQQQQQQKZZK..",
        "KSQQQQQQQQQQQQQQQQQQQQQQZLLZK.",
        ".KQQQQQQQQQQQQQQQQQQQQQQZzZZK.",
        ".KDDQQQQQQQQQQQQQQQQQQQQZzZzK.",
        "..KDQQQQQQQQQQQQQQQQFFQQZSSSK.",
        "..KDQQQQQQQQQQQQQQQQQQQQKZZK..",
        "...KSSSSSSSSSSSSSSSSSSSK.KK...",
        "....KSSSSSSSSSSSSSSSSSK.......",
        ".....KKDDDDDDDDDDDDDKKK......."
    )
    val PIG_LEGS = PixelSprite(
        "....KDDDKDDDDDDKSSSKSSSK......",
        "....KDDDKDDDKKKKSSSKSSSK......",
        "....KDDDKDDDK..KDDDKDDDK......",
        ".....KKK.KKK....KKK.KKK......."
    )
    val PIG_PILE = PixelSprite(
        ".y**y...................y**y..",
        "g****g.................g****g.",
        "Gy**yG.y**y......y**y..Gy**yG.",
        "g****gg****g....g****g.g****g.",
        "Gy**yGGy**yGy**yGy**yGy*Gy**yG",
        "gggggggggggggggggggggggggggggg",
        "GGGGGGGGGGGGGGGGGGGGGGGGGGGGGG"
    )
    val PIG_EYES_OPEN = PixelSprite(
        "E+",
        "EE"
    )
    val PIG_EYES_BLINK = PixelSprite(
        "..",
        "EE"
    )
    val PIG_EYES_HAPPY = PixelSprite(
        ".E.",
        "E.E"
    )

    /** Coin spin frames, from full face to edge-on. */
    val COIN_FRAMES = arrayOf(COIN0, COIN1, COIN2, COIN3)

    /** Piggy scene grid: 30×32; the coin pile meets the floor at row 30. */
    const val PIG_GRID_WIDTH = 30
    const val PIG_GRID_HEIGHT = 32
    const val PIG_FLOOR_ROW = 30
    /** First pig row (rows above are the floating coin), first leg row, first coin-pile row, and the eye overlay origin. */
    const val PIG_BODY_TOP = 8
    const val PIG_LEGS_TOP = 25
    const val PIG_PILE_TOP = 25
    const val PIG_EYE_X = 19
    const val PIG_EYE_Y = 16
    /** Floating coin position above the slot. */
    const val PIG_COIN_X = 8
    const val PIG_COIN_Y = 0
}
