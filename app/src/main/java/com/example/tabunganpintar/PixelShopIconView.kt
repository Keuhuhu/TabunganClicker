package com.example.tabunganpintar

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import android.graphics.drawable.GradientDrawable

/** A tiny 7x7 pixel-art symbol used by Shop cards. */
enum class ShopPixelSymbol(val itemId: String, val pixels: List<String>) {
    COIN_POUCH("freelance", listOf("..###..", ".#####.", "##+###+", "#.....#", "#..#..#", "#..#..#", ".#####.")),
    TAKEOUT_BAG("small_business", listOf("..#.#..", "..###..", ".#####.", "##...##", "##+..##", "##...##", ".#####.")),
    CHARGER("store", listOf("...#...", "...##..", ".#####.", ".##+##.", ".##+##.", "...#...", "...#...")),
    RISOL("company", listOf("..###..", ".#####.", "##+++##", "##+++##", "##+++##", ".#####.", "..###..")),
    NOODLES("instant_noodles", listOf(".#.#.#.", "#.#.#.#", ".#####.", "#######", ".#####.", "..###..", "...#...")),
    SNEAKER("shoe_laundry", listOf("...##..", "..####.", ".#####.", "#######", "##..###", ".#####+", "..###++")),
    STORE_FRONT("campus_mart", listOf("#.#.#.#", "#######", "##...##", "##+..##", "##...##", "#######", "#######")),
    DORM("boarding_house", listOf("...#...", "..###..", ".#####.", "##...##", "##.#.##", "##...##", "#######")),
    BANK("banking_company", listOf("...#...", "..###..", ".#####.", "#######", "##.#.##", "##.#.##", "#######")),
    PICKAXE("coal_mine", listOf("#..#..#", ".##.##.", "..###..", "...#...", "..##...", ".##....", "##.....")),
    OIL_BARREL("oil_refinery", listOf(".#####.", "##...##", "##+..##", "##..+##", "##...##", "##...##", ".#####.")),
    CARGO_SHIP("cargo_fleet", listOf(".......", "#.....#", "##...##", "#######", ".#####.", "..###..", "...#...")),
    MONEY_CROWN("money_empire", listOf("#.#.#.#", "#######", ".##+##.", ".#####.", "##...##", "##...##", ".#####.")),
    ASTEROID("asteroid_mining", listOf("...##..", "..####.", ".###.##", "##+####", ".######", "..####.", "...##..")),
    TIME_CLOCK("time_machine", listOf(".#####.", "##...##", "#..#..#", "#..##.#", "#..#++#", "##...##", ".#####.")),
    DOUBLE_TAP("double_click", listOf(".#...#.", "###.###", ".#...#.", ".......", ".#...#.", "###.###", ".#...#.")),
    VIP_CROWN("vip", listOf("#.#.#.#", "#######", ".#####.", "..###..", "..###..", ".#####.", ".......")),
    JACKPOT("jackpot", listOf("#######", "##...##", "##+#+##", "##+#+##", "##+++##", "#######", ".#####.")),
    CAT_PAW("auto_tap_cat", listOf("..#.#..", ".#...#.", ".......", "..###..", ".#####.", ".#####.", "..###..")),
    ARMORED_PIG("reinforced_piggy_bank", listOf("...#...", "..###..", ".#####.", "##...##", "##+#.##", ".##+##.", "..###..")),
    CASH_REGISTER("cashier24h", listOf(".#####.", "##...##", "###+###", "#######", "##.#.##", "###+###", ".#####.")),
    DISCOUNT_TAG("wholesale_discount", listOf("######.", "#....##", "#....##", "######.", "...##..", "..##...", ".##....")),
    CLOCK_WRENCH("time_machine_diy", listOf(".#####.", "##...##", "#..#..#", "#..##.#", "#..#..#", "##...##", ".##.##.")),
    INSURANCE_SHIELD("loss_insurance", listOf("#######", "##...##", ".##.##.", "..###..", "...#...", "...#...", ".......")),
    LUCKY_COIN("lucky_coin", listOf(".##.##.", "###.###", ".#####.", "..###..", "...#...", ".#####.", ".......")),
    UNKNOWN("", listOf("...#...", "..###..", ".#####.", "#######", ".#####.", "..###..", "...#..."));

    companion object {
        private val byItemId = values().filter { it.itemId.isNotEmpty() }.associateBy { it.itemId }
        fun forItemId(itemId: String): ShopPixelSymbol = byItemId[itemId] ?: UNKNOWN
    }
}

class PixelShopIconView(context: Context) : View(context) {
    private val paint = Paint().apply {
        isAntiAlias = false
        style = Paint.Style.FILL
    }
    private var symbol = ShopPixelSymbol.UNKNOWN
    private var accentColor = context.getColor(R.color.arcade_gold)
    private val highlightColor = 0xFFF5FBFF.toInt()
    private val goldColor = context.getColor(R.color.arcade_gold)
    private val density = resources.displayMetrics.density

    fun bind(symbol: ShopPixelSymbol, accentColor: Int, itemName: String) {
        this.symbol = symbol
        this.accentColor = accentColor
        background = GradientDrawable().apply {
            setColor(context.getColor(R.color.arcade_blue_top))
            setStroke((2 * density).toInt().coerceAtLeast(1), accentColor)
            cornerRadius = 12 * density
        }
        contentDescription = "Simbol pixel $itemName"
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val rows = symbol.pixels
        val columns = rows.maxOfOrNull { it.length } ?: return
        val cellSize = (minOf(width, height) * 0.62f / columns).toInt().coerceAtLeast(1).toFloat()
        val left = (width - columns * cellSize) / 2f
        val top = (height - rows.size * cellSize) / 2f
        rows.forEachIndexed { rowIndex, row ->
            row.forEachIndexed { columnIndex, pixel ->
                paint.color = when (pixel) {
                    '#' -> accentColor
                    '+' -> highlightColor
                    '*' -> goldColor
                    else -> return@forEachIndexed
                }
                val x = left + columnIndex * cellSize
                val y = top + rowIndex * cellSize
                canvas.drawRect(x, y, x + cellSize, y + cellSize, paint)
            }
        }
    }
}
