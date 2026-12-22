package com.maditrade.app.engine.smc

enum class SwingType { HH, HL, LH, LL, H, L }
enum class Direction { BULLISH, BEARISH }

data class SwingPoint(
    val index: Int,
    val time: Long,
    val price: Double,
    val isHigh: Boolean,
    val type: SwingType
)

data class StructureBreak(
    val index: Int,
    val time: Long,
    val fromIndex: Int,
    val price: Double,
    val direction: Direction,
    val isChoch: Boolean // true = CHoCH, false = BOS
)

data class OrderBlock(
    val index: Int,
    val time: Long,
    val top: Double,
    val bottom: Double,
    val mid: Double,
    val direction: Direction,
    val mitigated: Boolean,
    val touchCount: Int
)

data class FvgZone(
    val index: Int,
    val time: Long,
    val top: Double,
    val bottom: Double,
    val direction: Direction,
    val filled: Boolean
)

data class LiquidityLevel(
    val price: Double,
    val label: String, // "EQH" | "EQL" | "PDH" | "PDL"
    val startIndex: Int,
    val swept: Boolean,
    val sweptIndex: Int?
)

data class PremiumDiscountZone(
    val rangeHigh: Double,
    val rangeLow: Double,
    val equilibrium: Double
) {
    fun isDiscount(price: Double): Boolean = price < equilibrium
    fun isPremium(price: Double): Boolean = price > equilibrium
    fun pctPosition(price: Double): Double {
        val span = (rangeHigh - rangeLow).coerceAtLeast(1e-9)
        return ((price - rangeLow) / span).coerceIn(0.0, 1.0)
    }
}

data class OteZone(
    val direction: Direction,
    val fib618: Double,
    val fib705: Double,
    val fib786: Double
) {
    val top: Double get() = maxOf(fib618, fib786)
    val bottom: Double get() = minOf(fib618, fib786)
}

data class SmcSnapshot(
    val swings: List<SwingPoint>,
    val breaks: List<StructureBreak>,
    val orderBlocks: List<OrderBlock>,
    val fvgs: List<FvgZone>,
    val liquidity: List<LiquidityLevel>,
    val premiumDiscount: PremiumDiscountZone?,
    val ote: OteZone?,
    val bias: Direction?
) {
    companion object {
        val EMPTY = SmcSnapshot(
            emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), null, null, null
        )
    }
}
