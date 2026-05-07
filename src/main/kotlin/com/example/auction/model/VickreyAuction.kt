package com.example.auction.model

import com.example.auction.model.AuctionRules.Vickrey
import com.example.auction.model.MonetaryAmount.Companion.ZERO
import com.example.pii.UserId
import java.util.Currency

fun VickreyAuction(
    id: AuctionId,
    seller: UserId,
    description: String,
    currency: Currency,
    reserve: MonetaryAmount,
    commission: MonetaryAmount = ZERO,
    chargePerBid: MonetaryAmount = ZERO
) = newAuction(
    rules = Vickrey,
    id = id,
    seller = seller,
    description = description,
    currency = currency,
    reserve = reserve,
    commission = commission,
    chargePerBid = chargePerBid
)

fun vickreyAuctionWinner(auction: Auction): AuctionWinner? {
    return auction.bids
        .associateBy { it.buyer }
        .values
        .sortedByDescending { it.amount }
        .take(2)
        .run {
            when {
                isEmpty() -> null
                last().amount < auction.reserve -> null
                else -> AuctionWinner(first().buyer, last().amount)
            }
        }
}
