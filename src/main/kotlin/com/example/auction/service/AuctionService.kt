package com.example.auction.service

import com.example.auction.model.AuctionId

interface AuctionService {
    fun listAuctions(count: Int, after: AuctionId): List<AuctionSummary>
    fun createAuction(rq: CreateAuctionRequest): AuctionId
    
    fun placeBid(bid: BidRequest, auctionId: AuctionId): Fallible<Unit>
    fun closeAuction(auctionId: AuctionId): Fallible<AuctionResult>
}
