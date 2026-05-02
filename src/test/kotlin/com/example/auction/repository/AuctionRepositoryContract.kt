package com.example.auction.repository

import com.example.auction.AuctionId
import com.example.auction.acceptance.EUR
import com.example.auction.alice
import com.example.auction.bob
import com.example.auction.model.Auction
import com.example.auction.model.AuctionId
import com.example.auction.model.AuctionWinner
import com.example.auction.model.ClosedAuction
import com.example.auction.model.MonetaryAmount
import com.example.auction.model.OpenAuction
import com.example.auction.model.SettlingAuction
import com.example.auction.newBlindAuction
import com.example.auction.newReverseAuction
import com.example.auction.newVickreyAuction
import com.example.auction.predecessor
import com.example.auction.streamPages
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail

interface AuctionRepositoryContract {
    val repository: AuctionRepository
    
    @Test
    fun `save a new auction`() {
        val auction = newBlindAuction()
        
        repository.addAuction(auction)
        val auctionId = auction.id
        val loaded = load<OpenAuction>(auctionId)
        
        assertEquals(auction.seller, loaded.seller, "seller")
        assertEquals(auction.description, loaded.description, "description")
        assertTrue(auction.reserve.compareTo(loaded.reserve) == 0, "reserve")
        assertEquals(auction.currency, loaded.currency, "currency")
        assertNull(auction.winner, "winner")
    }
    
    @Test
    fun `returns null when no auction found`() {
        assertNull(repository.getAuction(AuctionId(99)), "loaded")
    }
    
    @Test
    fun `adding bids`() {
        val auction = newBlindAuction()
            .also { repository.addAuction(it) }
        
        load<OpenAuction>(auction.id)
            .placeBid(alice, 1.EUR)
            .placeBid(bob, 2.EUR)
            .also { repository.updateAuction(it) }
        
        val loaded = repository.getAuction(auction.id)
            ?: fail("could not reload auction ${auction.id}")
        
        assertEquals(alice, loaded.bids[0].buyer)
        assertEquals(MonetaryAmount("1.00"), loaded.bids[0].amount)
        
        assertEquals(bob, loaded.bids[1].buyer)
        assertEquals(MonetaryAmount("2.00"), loaded.bids[1].amount)
    }
    
    @Test
    fun `saving and loading the winner`() {
        val auction = newBlindAuction()
            .also { repository.addAuction(it) }
        
        val auctionId = auction.id
        
        load<OpenAuction>(auction.id)
            .placeBid(alice, 1.EUR)
            .placeBid(bob, 2.EUR)
            .also { repository.updateAuction(it) }
        
        load<OpenAuction>(auctionId)
            .closed()
            .also { repository.updateAuction(it) }
        
        val loaded = load<ClosedAuction>(auctionId)
        assertNotNull(loaded.winner)
        assertEquals(AuctionWinner(bob, MonetaryAmount("2.00")), loaded.winner)
    }
    
    @Test
    fun `listing open auctions`() {
        val auctions = listOf(
            newBlindAuction(1),
            newVickreyAuction(2),
            newReverseAuction(3),
            newBlindAuction(4)
        ).sortedBy { it.id }
        auctions.forEach { repository.addAuction(it) }
        
        val savedIds = auctions.map { it.id }.toSet()
        val loaded = streamOpenAuctions(after = auctions[0].id.predecessor())
            .filter { it.id in savedIds }
        
        assertEquals(auctions.map { it.id }.toSet(), loaded.map { it.id }.toSet())
    }
    
    fun streamOpenAuctions(after: AuctionId) =
        streamPages(after, Auction::id, repository::listOpenAuctions)
    
    @Test
    fun `listing auctions for settlement and recording settled auctions`() {
        val auctionIds = (1..4)
            .map { i -> newBlindAuction(i) }
            .onEach { repository.addAuction(it) }
            .map { it.id }
            .sorted()
        
        auctionIds.forEach { id ->
            load<OpenAuction>(id)
                .closed()
                .let { repository.updateAuction(it) }
        }
        
        val closed = streamPages(
            auctionIds.first().predecessor(), { it }, repository::listForSettlement)
            .filter { it in auctionIds }
            .toList()
        
        assertEquals(auctionIds, closed, "all auctions should be closed")
        
        closed.forEach { id ->
            load<SettlingAuction>(id)
                .settled()
                .let { repository.updateAuction(it) }
        }
        
        val remaining = streamPages(
            auctionIds.first().predecessor(), { it }, repository::listForSettlement)
            .count { it in auctionIds }
        
        assertEquals(0, remaining, "should be no auctions remaining to be settled")
    }
}

inline fun <reified A : Auction> AuctionRepositoryContract.load(auctionId: AuctionId): A {
    return repository.getAuction(auctionId)
        .let { it ?: fail("could not load auction $auctionId") }
        .let { it as? A
            ?: fail("wrong auction state, expected ${A::class.simpleName}, was ${it::class.simpleName}")
        }
}
