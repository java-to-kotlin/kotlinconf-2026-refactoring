package com.example.auction.model

import com.example.auction.model.AuctionRules.Reverse
import com.example.auction.model.MonetaryAmount.Companion.ZERO
import com.example.pii.UserId
import java.util.Currency

fun ReverseAuction(
    id: AuctionId,
    seller: UserId,
    description: String,
    currency: Currency,
    reserve: MonetaryAmount = ZERO,
    commission: MonetaryAmount = ZERO,
    chargePerBid: MonetaryAmount = ZERO
): Auction {
    return newAuction(
        rules = Reverse,
        id = id,
        seller = seller,
        description = description,
        currency = currency,
        reserve = reserve,
        commission = commission,
        chargePerBid = chargePerBid
    )
}


fun reverseAuctionWinner(auction: Auction): AuctionWinner? {
    return auction.bids.filter { it.amount >= auction.reserve }
        .uniqueBy { it.amount }
        .minByOrNull { it.amount }
        ?.toWinner()
}

private fun <T, U> List<T>.uniqueBy(f: (T) -> U) =
    groupBy(f).values.mapNotNull { it.singleOrNull() }
