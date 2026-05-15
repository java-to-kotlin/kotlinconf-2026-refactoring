package com.example.auction.acceptance

import kotlin.test.Test
import kotlin.test.assertTrue


interface ListingAuctionsTests : AuctionTesting {
    @Test
    fun `paging through auctions`() {
        val sandra = aUser("sandra")
        
        val bob = aUser("bob")
        
        val auctions = (1..8)
            .map { i -> sandra.createBlindAuction("Auction $i", i.EUR) }
            .sorted()
        
        val precedingAuction = auctions.first()
        val remainingAuctions = auctions.drop(1)
        
        val loaded = bob.listAllAuctions(after = precedingAuction)
            .map { it.id }
            .toSet()
        
        assertTrue(loaded.containsAll(remainingAuctions),
            "did not find all the saved auctions")
    }
}
