package com.example.auction.service

import com.example.auction.model.AuctionId
import dev.forkhandles.result4k.orThrow

interface AuctionService {
    fun listAuctions(count: Int, after: AuctionId): List<AuctionSummary>
    fun createAuction(rq: CreateAuctionRequest): AuctionId
    fun placeBid(auctionId: AuctionId, bid: BidRequest)
    
    fun closeAuction(auctionId: AuctionId): Fallible<AuctionResult>
}

fun AuctionService.closeAuctionOrThrow(auctionId: AuctionId): AuctionResult =
    closeAuction(auctionId).orThrow()
