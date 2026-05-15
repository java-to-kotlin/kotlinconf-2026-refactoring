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
    
    override fun decideWinner(): AuctionWinner? {
        val bidsByAmount = mutableMapOf<MonetaryAmount, MutableList<Bid>>()
        for (bid in bids) if (bid.amount >= reserve) {
            var bidGroup = bidsByAmount[bid.amount]
            if (bidGroup == null) {
                bidGroup = mutableListOf()
                bidsByAmount[bid.amount] = bidGroup
            }
            bidGroup.add(bid)
        }
        
        var lowestUniqueBid: Bid? = null
        
        for (bids in bidsByAmount.values) if (bids.size == 1) {
            val bid = bids.single()
            if (lowestUniqueBid == null || bid.amount < lowestUniqueBid.amount) {
                lowestUniqueBid = bid
            }
        }
        
        return lowestUniqueBid?.toWinner()
    }
}
