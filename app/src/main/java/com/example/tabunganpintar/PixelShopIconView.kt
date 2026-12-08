package com.example.tabunganpintar

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import kotlin.math.floor

/**
 * 12×12 pixel-art sprites for Shop cards, one per usaha and upgrade. '#', 'h' and 's' follow the
 * card's accent (plain, lightened, darkened); every other key is a [PixelPalette] color.
 */
internal enum class ShopPixelSymbol(val itemId: String, val sprite: PixelSprite) {
    POCKET_MONEY(
        "freelance",
        PixelSprite(
            "............",
            "............",
            ".nnnnnnnn...",
            ".nhhhhhhn...",
            ".nhh**hhn...",
            ".nhh**hhn**.",
            ".nhhhhhh*yy*",
            ".nnnnnn*y**g",
            "......*y*y*g",
            "......*y**yg",
            ".......*yyg.",
            "........gg.."
        )
    ),
    TAKEOUT_BAG(
        "small_business",
        PixelSprite(
            "....bbbb....",
            "...b....b...",
            "...b....b...",
            ".wwwwwwwwww.",
            ".wwwwwwwwwm.",
            ".ww######wm.",
            ".ww#hhhh#wm.",
            ".ww#hhhh#wm.",
            ".ww######wm.",
            ".wwwwwwwwwm.",
            ".wwwwwwwwwm.",
            "..mmmmmmmm.."
        )
    ),
    CHARGER(
        "store",
        PixelSprite(
            "...kkkkkk...",
            "..kmmmmmmk..",
            "..kcccccck..",
            "..kcccc*ck..",
            "..kccc**ck..",
            "..kcc**cck..",
            "..kc*****k..",
            "..kccc**ck..",
            "..kcc**cck..",
            "..kcc*ccck..",
            "..kmmmmmmk..",
            "...kkkkkk..."
        )
    ),
    RISOL(
        "company",
        PixelSprite(
            "............",
            "............",
            "....oooooo..",
            "..oo*o*o*oo.",
            ".o*bo*o*ob*o",
            ".obbwwwwwbbo",
            ".o*wpwpwpw*o",
            ".obbwwwwwbbo",
            ".o*bo*o*ob*o",
            "..oo*o*o*oo.",
            "....oooooo..",
            "............"
        )
    ),
    NOODLES(
        "instant_noodles",
        PixelSprite(
            "..w..w..b...",
            "...w..w.b...",
            "..w..w..b.b.",
            "........b.b.",
            ".yyyyyyyyyy.",
            "#y*yy*yy*yy#",
            "#hhhhhhhhhh#",
            ".#hhrhhhhh#.",
            ".#hhhhhrhh#.",
            "..#ssssss#..",
            "...######...",
            "............"
        )
    ),
    SNEAKER(
        "shoe_laundry",
        PixelSprite(
            "........+.+.",
            "......c..c..",
            ".....+.c....",
            "..####......",
            "..#ww#......",
            "..#ww######.",
            "..#hhhhhhh##",
            ".##h#h#hhhh#",
            ".#hhhhhhhhh#",
            ".wwwwwwwwwww",
            ".mmmmmmmmmmm",
            "............"
        )
    ),
    STORE_FRONT(
        "campus_mart",
        PixelSprite(
            "............",
            ".rwrwrwrwrw.",
            "rwrwrwrwrwrw",
            "rwrwrwrwrwrw",
            ".m########m.",
            ".m#cc##cc#m.",
            ".m#c+##c+#m.",
            ".m#cc##cc#m.",
            ".m###bb###m.",
            ".m###bb###m.",
            ".m###b*###m.",
            "kkkkkkkkkkkk"
        )
    ),
    DORM(
        "boarding_house",
        PixelSprite(
            ".....rr.....",
            "....rrrr....",
            "...rrrrrr...",
            "..rrrrrrrr..",
            ".rrrrrrrrrr.",
            "..########..",
            "..#y#y#y#y..",
            "..##########",
            "..#y#y#y#y#.",
            "..####bb###.",
            "..####b*###.",
            "kkkkkkkkkkkk"
        )
    ),
    BANK(
        "banking_company",
        PixelSprite(
            ".....**.....",
            "....****....",
            "...******...",
            "..********..",
            ".wwwwwwwwww.",
            "..w.w..w.w..",
            "..w.w..w.w..",
            "..w.w..w.w..",
            "..w.w..w.w..",
            ".wwwwwwwwww.",
            "mmmmmmmmmmmm",
            "............"
        )
    ),
    PICKAXE(
        "coal_mine",
        PixelSprite(
            "..mmm.......",
            ".m+mmm......",
            "m....bmm....",
            ".....b.m....",
            "....b...m...",
            "...b........",
            "..b.........",
            ".b.....kkk..",
            "b.....kmkkk.",
            ".....kkkkmkk",
            "....kkmkkkkk",
            "...kkkkkkkkk"
        )
    ),
    OIL_BARREL(
        "oil_refinery",
        PixelSprite(
            "......k.....",
            ".....kk.....",
            "....kkkk....",
            "...kkk+k....",
            "...kkkkk....",
            "....kkk.....",
            ".##########.",
            ".#hhhhhhhh#.",
            ".##########.",
            ".#hhhhhhhh#.",
            ".##########.",
            "..ssssssss.."
        )
    ),
    CARGO_SHIP(
        "cargo_fleet",
        PixelSprite(
            "............",
            "........w...",
            "........w...",
            "..rrcc*.ww..",
            "..rrcc*.ww..",
            "..oonnc.ww..",
            "############",
            ".#hhhhhhhhh#",
            "..#########.",
            "..cc..cc..c.",
            "cc..cc..cc..",
            "............"
        )
    ),
    MONEY_CROWN(
        "money_empire",
        PixelSprite(
            "*..*..*..*..",
            "**.***.***..",
            "**********..",
            "*r**c**r**..",
            "**********..",
            "............",
            ".nnnnnnnnnn.",
            ".nhhhhhhhhn.",
            ".nnnnnnnnnn.",
            ".nhhhhhhhhn.",
            ".nnnnnnnnnn.",
            "..gggggggg.."
        )
    ),
    ASTEROID(
        "asteroid_mining",
        PixelSprite(
            "..........+.",
            "...mmmm....+",
            "..mmwmmmm...",
            ".mmmmm*mmm..",
            ".mmkkmmm*m..",
            "mmmkkmmmmmm.",
            "mmmmmm*mkkm.",
            ".m*mmmmmkkm.",
            ".mmmmkkmmm..",
            "..mmmkkmm...",
            "...mmmmm....",
            "+..........."
        )
    ),
    HOURGLASS(
        "time_machine",
        PixelSprite(
            ".wwwwwwwwww.",
            "..w......w..",
            "..w*****.w..",
            "...w***.w...",
            "....w*.w....",
            ".....ww.....",
            ".....ww.....",
            "....w..w....",
            "...w..*.w...",
            "..w..***.w..",
            ".wwwwwwwwww.",
            "............"
        )
    ),
    DOUBLE_TAP(
        "double_click",
        PixelSprite(
            ".*...w......",
            "..*.www.*...",
            "...*www*....",
            "*..*www.*...",
            "...wwwwwww..",
            ".w.wwwwwwww.",
            ".wwwwwwwwww.",
            ".wwwwwwwwww.",
            "..wwwwwwww..",
            "...wwwwww...",
            "...######...",
            "...######..."
        )
    ),
    GACHA_TICKET(
        "vip",
        PixelSprite(
            "............",
            "............",
            "############",
            "#hhhhhhhhhh#",
            "#hwhwwwhhhh#",
            ".hwhwhwhwhw.",
            ".hwhwhwhhwh.",
            "#hwhwwwhwhw#",
            "#hhhhhhhhhh#",
            "############",
            "ssssssssssss",
            "............"
        )
    ),
    LUCKY_CLOVER(
        "jackpot",
        PixelSprite(
            "..nnn..nnn..",
            ".nnnnnnnnnn.",
            ".nn+nnnn+nn.",
            ".nnnnNNnnnn.",
            "..nnNNNNnn..",
            "..nnNNNNnn..",
            ".nnnnNNnnnn.",
            ".nn+nnNn+nn.",
            ".nnnnnNNnnn.",
            "..nnn..NNn..",
            "........NN..",
            ".........NN."
        )
    ),
    CAT(
        "auto_tap_cat",
        PixelSprite(
            ".o........o.",
            ".oo......oo.",
            ".ooo....ooo.",
            ".oooooooooo.",
            "oooooooooooo",
            "oonkoooonkoo",
            "oooooooooooo",
            "wwooopppooww",
            "oooo.ww.oooo",
            ".oooooooooo.",
            "..oooooooo..",
            "............"
        )
    ),
    ARMORED_PIG(
        "reinforced_piggy_bank",
        PixelSprite(
            "....mmmm....",
            "...m+mmmm...",
            "..mmmmmmmm..",
            "..kkkkkkkk..",
            ".pppppppppp.",
            "ppkppppppppp",
            "ppppppppPPpp",
            "pppppppppPPp",
            "pppppppppppp",
            ".pppppppppp.",
            "..pp....pp..",
            "..pp....pp.."
        )
    ),
    CASH_REGISTER(
        "cashier24h",
        PixelSprite(
            "...kkkkkk...",
            "...kn24nk...",
            "...kkkkkk...",
            "....m..m....",
            ".##########.",
            ".#w.w.w.hh#.",
            ".#.w.w.whh#.",
            ".#w.w.w.hh#.",
            ".##########.",
            "#ssssssssss#",
            "#ss**ssssss#",
            "############"
        )
    ),
    DISCOUNT_CARD(
        "wholesale_discount",
        PixelSprite(
            "............",
            "............",
            "############",
            "#hhhhhhhhhh#",
            "#kkkkkkkkkk#",
            "#hhhhhhhhhh#",
            "#hrrhhhhrhh#",
            "#hrrhhhrhhh#",
            "#hhhhhrhhhh#",
            "#hhhhrhhrrh#",
            "#hhhrhhhrrh#",
            "############"
        )
    ),
    CLOCK_WRENCH(
        "time_machine_diy",
        PixelSprite(
            "..wwwwww....",
            ".w..*...w...",
            "w...*....w..",
            "w...*....w..",
            "w...***..w..",
            "w........w..",
            ".w......w.mm",
            "..wwwwww.mmm",
            "........mmm.",
            ".......mmm..",
            "......mmm...",
            ".....mm....."
        )
    ),
    INSURANCE_SHIELD(
        "loss_insurance",
        PixelSprite(
            ".##########.",
            "##hhhhhhhh##",
            "#hhhhhhhhhh#",
            "#hhhhhhhhwh#",
            "#hhhhhhhwwh#",
            "#hwhhhhwwhh#",
            "#hwwhhwwhhh#",
            ".#hwwwwhhh#.",
            ".#hhwwhhhh#.",
            "..#hhhhhh#..",
            "...##hh##...",
            ".....##....."
        )
    ),
    LUCKY_COIN(
        "lucky_coin",
        PixelSprite(
            "...******...",
            "..*yyyyyy*..",
            ".*yynnynny*.",
            "*yynnnnnnyyg",
            "*yynnnnnnyyg",
            "*yyynnnnyyyg",
            "*yynnnnnnyyg",
            "*yynnybnnyyg",
            ".*yyyybyyyg.",
            "..*yybyyyg..",
            "...ggggggg..",
            "............"
        )
    ),
    UNKNOWN(
        "",
        PixelSprite(
            "....****....",
            "...*yyyy*...",
            "..*yy**yy*..",
            "..*y*..*y*..",
            "......*y*...",
            ".....*y*....",
            ".....*y*....",
            "............",
            ".....*y*....",
            ".....***....",
            "............",
            "............"
        )
    );

    companion object {
        private val byItemId = values().filter { it.itemId.isNotEmpty() }.associateBy { it.itemId }
        fun forItemId(itemId: String): ShopPixelSymbol = byItemId[itemId] ?: UNKNOWN
    }
}

/**
 * Shop card icon: a recessed slot with a dithered glow in the card's accent, the item sprite with a hard
 * shadow, and a green check badge once an upgrade is owned. Items the player cannot afford yet are
 * drawn faded toward grey.
 */
class PixelShopIconView(context: Context) : View(context) {
    private val paint = Paint().apply {
        isAntiAlias = false
        style = Paint.Style.FILL
    }
    private val unit = context.pixelUnit().toFloat()
    private val slot = insetFrame(context)
    private var symbol = ShopPixelSymbol.UNKNOWN
    private var accentColor = context.getColor(R.color.gold)
    private var lightColor = accentColor
    private var darkColor = accentColor
    private var glowColor = accentColor
    private var dimAmount = 0f
    private var owned = false
    private val shadowColor = context.getColor(R.color.pixel_shadow)
    private val badgeColor = context.getColor(R.color.green_dark)

    init {
        background = slot
    }

    internal fun bind(symbol: ShopPixelSymbol, accentColor: Int, itemName: String, dim: Float = 0f, owned: Boolean = false) {
        this.symbol = symbol
        this.accentColor = accentColor
        dimAmount = dim.coerceIn(0f, 1f)
        this.owned = owned
        lightColor = PixelPalette.lighten(accentColor, 0.45f)
        darkColor = PixelPalette.darken(accentColor, 0.45f)
        glowColor = PixelPalette.mix(context.getColor(R.color.panel_inset), accentColor, if (dimAmount > 0f) 0.08f else 0.22f)
        slot.borderColor = if (dimAmount > 0f) context.getColor(R.color.disabled_stroke) else PixelPalette.darken(accentColor, 0.2f)
        slot.invalidateSelf()
        contentDescription = "Simbol pixel $itemName"
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val sprite = symbol.sprite
        val size = minOf(width, height).toFloat()

        // Glow: a solid core of accent-tinted pixels fading out in a checkerboard ring.
        val cx = width / 2f
        val cy = height / 2f
        val radius = size * 0.36f
        paint.color = glowColor
        var y = floor((cy - radius) / unit) * unit
        while (y < cy + radius) {
            var x = floor((cx - radius) / unit) * unit
            while (x < cx + radius) {
                val dx = x + unit / 2 - cx
                val dy = y + unit / 2 - cy
                val d = kotlin.math.sqrt(dx * dx + dy * dy) / radius
                val checker = ((x / unit).toInt() + (y / unit).toInt()) and 1 == 0
                if (d < 0.62f || (d < 1f && checker)) canvas.drawRect(x, y, x + unit, y + unit, paint)
                x += unit
            }
            y += unit
        }

        // Whole-pixel cells so every sprite pixel stays square and crisp; +1 leaves room for the shadow.
        val cell = floor(size * 0.72f / (sprite.width + 1)).coerceAtLeast(1f)
        val left = floor((width - (sprite.width + 1) * cell) / 2f)
        val top = floor((height - (sprite.height + 1) * cell) / 2f)
        val fade = dimAmount
        sprite.draw(canvas, paint, left, top, cell, shadowColor) { key ->
            val color = when (key) {
                '#' -> accentColor
                'h' -> lightColor
                's' -> darkColor
                else -> PixelPalette.color(key)
            } ?: return@draw null
            if (fade > 0f) PixelPalette.dim(color, fade) else color
        }

        if (owned) {
            // Check badge in the bottom-right corner.
            val check = Sprites.CHECK
            val badgeCell = floor(size / 22f).coerceAtLeast(1f)
            val bx = width - (check.width + 2) * badgeCell
            val by = height - (check.height + 2) * badgeCell
            paint.color = badgeColor
            canvas.drawRect(bx - badgeCell, by - badgeCell, width - badgeCell, height - badgeCell, paint)
            check.draw(canvas, paint, bx, by, badgeCell)
        }
    }
}
