package com.example.auction.model

import com.example.auction.model.AuctionRules.Reverse
import com.example.auction.model.AuctionState.open
import com.example.pii.UserId
import java.util.Currency

fun ReverseAuction(
    seller: UserId,
    description: String,
    currency: Currency,
    reserve: MonetaryAmount = MonetaryAmount.ZERO,
    commission: MonetaryAmount = MonetaryAmount.ZERO,
    chargePerBid: MonetaryAmount = MonetaryAmount.ZERO,
    id: AuctionId
) = Auction(
    seller = seller,
    description = description,
    currency = currency,
    reserve = reserve,
    commission = commission,
    chargePerBid = chargePerBid,
    id = id,
    state = open,
    bids = mutableListOf(),
    winner = null,
    rules = Reverse
)

fun reverseAuctionWinner(auction: Auction): AuctionWinner? {
    return auction.bids.filter { it.amount >= auction.reserve }
        .uniqueBy { it.amount }
        .minByOrNull { it.amount }
        ?.toWinner()
}

private fun <T, U> List<T>.uniqueBy(f: (T) -> U) =
    groupBy(f).values.mapNotNull { it.singleOrNull() }
