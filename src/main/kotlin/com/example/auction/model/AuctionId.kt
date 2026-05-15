package com.example.auction.model

import java.util.UUID.randomUUID

@JvmInline
value class AuctionId(val value: String) : Comparable<AuctionId> {
    override fun toString() = value
    override fun compareTo(other: AuctionId) = value.compareTo(other.value)
    
    companion object {
        val NONE = AuctionId("")
        
        fun mint() = AuctionId("${randomUUID()}")
    }
}
