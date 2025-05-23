package com.example.auction.model

import com.example.pii.UserId

class Bid(
    val buyer: UserId,
    val amount: MonetaryAmount,
    val id: BidId = BidId.NONE
) {
    override fun toString(): String {
        return "Bid(buyer=$buyer, amount=$amount, id=$id)"
    }
}
