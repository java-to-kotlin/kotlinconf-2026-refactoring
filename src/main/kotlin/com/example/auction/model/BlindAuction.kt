package com.example.auction.model

import com.example.auction.model.AuctionRules.Blind
import com.example.auction.model.MonetaryAmount.Companion.ZERO
import com.example.pii.UserId
import java.util.Currency

fun BlindAuction(
    id: AuctionId,
    seller: UserId,
    description: String,
    currency: Currency,
    reserve: MonetaryAmount,
    commission: MonetaryAmount = ZERO,
    chargePerBid: MonetaryAmount = ZERO
) = newAuction(
    rules = Blind,
    id = id,
    seller = seller,
    description = description,
    currency = currency,
    reserve = reserve,
    commission = commission,
    chargePerBid = chargePerBid
)

fun blindAuctionWinner(auction: Auction) =
    auction.bids
        .associateBy { it.buyer }
        .values
        .maxByOrNull { it.amount }
        ?.takeIf { it.amount >= auction.reserve }
        ?.toWinner()
