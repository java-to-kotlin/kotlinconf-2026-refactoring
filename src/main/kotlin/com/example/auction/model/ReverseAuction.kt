package com.example.auction.model

import com.example.auction.model.AuctionRules.Reverse
import com.example.auction.model.AuctionState.open
import com.example.pii.UserId
import java.util.Currency

class ReverseAuction(
    seller: UserId,
    description: String,
    currency: Currency,
    reserve: MonetaryAmount = MonetaryAmount.ZERO,
    commission: MonetaryAmount = MonetaryAmount.ZERO,
    chargePerBid: MonetaryAmount = MonetaryAmount.ZERO,
    id: AuctionId,
    bids: MutableList<Bid> = mutableListOf(),
    state: AuctionState = open,
    winner: AuctionWinner? = null
) : Auction(
    seller = seller,
    description = description,
    currency = currency,
    reserve = reserve,
    commission = commission,
    chargePerBid = chargePerBid,
    id = id,
    state = state,
    bids = bids,
    winner = winner
) {
    override val rules = Reverse
}

fun reverseAuctionWinner(auction: Auction): AuctionWinner? {
    return auction.bids.filter { it.amount >= auction.reserve }
        .uniqueBy { it.amount }
        .minByOrNull { it.amount }
        ?.toWinner()
}

private fun <T, U> List<T>.uniqueBy(f: (T) -> U) =
    groupBy(f).values.mapNotNull { it.singleOrNull() }
