package com.example.auction.repository

import com.example.auction.model.Auction
import com.example.auction.model.AuctionId
import com.example.auction.model.AuctionState
import com.example.auction.model.AuctionState.closed
import com.example.auction.model.AuctionState.open


class InMemoryAuctionRepository : AuctionRepository {
    private val auctions = mutableMapOf<AuctionId,Auction>()
    
    override fun addAuction(auction: Auction) {
        auctions[auction.id] = auction
    }
    
    override fun getAuction(id: AuctionId) =
        auctions[id]
    
    override fun updateAuction(auction: Auction) {
        // TODO: ask Nat if I can delete this line. It doesn't seem needed because we mutate the auction
        // auctions[auction.id] = auction
    }
    
    override fun listOpenAuctions(count: Int, after: AuctionId) =
        listAuctions(open, count, after)

    override fun listForSettlement(count: Int, after: AuctionId) =
        listAuctions(closed, count, after).map { it.id }

    private fun listAuctions(state: AuctionState, count: Int, after: AuctionId): List<Auction> =
        auctions.values
            .filter { it.id > after && it.state == state }
            .sortedBy { it.id }
            .take(count)
}


class InMemoryAuctionRepositoryTest : AuctionRepositoryContract {
    override val repository = InMemoryAuctionRepository()
}
