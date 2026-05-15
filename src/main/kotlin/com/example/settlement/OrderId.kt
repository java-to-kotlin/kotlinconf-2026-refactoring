package com.example.settlement

import com.example.auction.model.AuctionId

@JvmInline
value class OrderId(val value: String) : Comparable<OrderId> {
    override fun toString() = value
    override fun compareTo(other: OrderId) = value.compareTo(other.value)
}

fun OrderId(auctionId: AuctionId): OrderId =
    OrderId("auction:$auctionId")
