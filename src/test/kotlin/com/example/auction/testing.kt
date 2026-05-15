package com.example.auction

import com.example.auction.model.AuctionId
import com.example.auction.model.BlindAuction
import com.example.auction.model.MonetaryAmount
import com.example.auction.model.Money
import com.example.auction.model.ReverseAuction
import com.example.auction.model.VickreyAuction
import com.example.pii.UserId
import java.math.BigDecimal
import java.util.Currency

val EUR = Currency.getInstance("EUR")
val GBP = Currency.getInstance("GBP")
val JPY = Currency.getInstance("JPY")
val JOD = Currency.getInstance("JOD")

fun Money(amount: Int, currency: Currency) =
    Money(amount.toBigDecimal(), currency).toWholeMinorUnits()

fun Money(amount: String, currency: Currency) =
    Money(amount.toBigDecimal(), currency)

val Int.percent get() = MonetaryAmount(BigDecimal(this).divide(100.toBigDecimal()))

fun AuctionId(n: Int) =
    AuctionId(n.toString())

fun newBlindAuction(n: Int = 1) = BlindAuction(
    id = AuctionId.mint(),
    seller = UserId("seller-$n"),
    description = "description-$n",
    currency = EUR,
    reserve = MonetaryAmount(1),
)

fun newVickreyAuction(n: Int = 1) = VickreyAuction(
    id = AuctionId.mint(),
    seller = UserId("seller-$n"),
    description = "description-$n",
    currency = EUR,
    reserve = MonetaryAmount(1),
)

fun newReverseAuction(n: Int = 1) = ReverseAuction(
    id = AuctionId.mint(),
    seller = UserId("seller-$n"),
    description = "description-$n",
    currency = EUR,
)

fun AuctionId.predecessor(): AuctionId =
    AuctionId(value.dropLast(1) + value.last().predecessor())

private fun Char.predecessor(): Char {
    return this - 1
}

val alice = UserId("alice")
val bob = UserId("bob")


fun <ID, T> streamPages(after: ID, id: (T) -> ID, getPage: (Int, ID) -> List<T>) =
    sequence {
        var page = getPage(10, after)
        while (page.isNotEmpty()) {
            yieldAll(page)
            page = getPage(10, id(page.last()))
        }
    }
