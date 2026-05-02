package com.example.auction.model

import com.example.auction.model.AuctionState.closed
import com.example.auction.model.AuctionState.open
import com.example.auction.model.AuctionState.settled
import com.example.auction.model.MonetaryAmount.Companion.ZERO
import com.example.pii.UserId
import com.example.settlement.Charge
import com.example.settlement.Collection
import com.example.settlement.OrderId
import com.example.settlement.SettlementInstruction
import java.math.RoundingMode.DOWN
import java.math.RoundingMode.UP
import java.util.Currency

sealed interface Auction {
    val rules: AuctionRules
    val id: AuctionId
    val seller: UserId
    val description: String
    val currency: Currency
    val reserve: MonetaryAmount
    val commission: MonetaryAmount
    val chargePerBid: MonetaryAmount
    val state: AuctionState
    val bids: List<Bid>
    val winner: AuctionWinner?
    
    fun placeBid(buyer: UserId, bid: Money): Auction
    fun closed(): Auction
    fun settled(): Auction
    fun settlement(): SettlementInstruction?
}

data class OpenAuction(
    override val rules: AuctionRules,
    override val id: AuctionId,
    override val seller: UserId,
    override val description: String,
    override val currency: Currency,
    override val reserve: MonetaryAmount,
    override val commission: MonetaryAmount,
    override val chargePerBid: MonetaryAmount,
    override val state: AuctionState,
    override val bids: List<Bid>,
    override val winner: AuctionWinner?
) : Auction {
    override fun placeBid(buyer: UserId, bid: Money): Auction {
        if (buyer == seller) {
            throw BadRequestException("shill bidding detected by $seller")
        }
        if (bid.currency != currency) {
            throw BadRequestException("bid in wrong currency, should be $currency")
        }
        if (bid.amount == ZERO) {
            throw BadRequestException("zero bid")
        }
        if (state != open) {
            throw WrongStateException("auction $id is closed")
        }
        
        return copy(bids = bids + Bid(buyer, bid.amount))
    }
    
    override fun closed(): Auction {
        if (state != open) {
            throw WrongStateException("auction $id not open")
        }
        
        // Yuck! I don't want to copy all these properties from one state to another all the timek
        return ClosedAuction(
            id = id,
            rules = rules,
            seller = seller,
            description = description,
            currency = currency,
            reserve = reserve,
            commission = commission,
            chargePerBid = chargePerBid,
            state = closed,
            bids = bids,
            winner = rules.decideWinner(this))
    }
    
    override fun settled(): Auction {
        if (state == open) {
            throw WrongStateException("auction $id not closed")
        }
        
        return copy(state = settled)
    }
    
    override fun settlement(): SettlementInstruction? {
        throw WrongStateException("auction $id not closed")
    }
}

data class ClosedAuction(
    override val rules: AuctionRules,
    override val id: AuctionId,
    override val seller: UserId,
    override val description: String,
    override val currency: Currency,
    override val reserve: MonetaryAmount,
    override val commission: MonetaryAmount,
    override val chargePerBid: MonetaryAmount,
    override val state: AuctionState,
    override val bids: List<Bid>,
    override val winner: AuctionWinner?
) : Auction {
    override fun placeBid(buyer: UserId, bid: Money): Auction {
        throw WrongStateException("auction $id is closed")
    }
    
    override fun closed(): Auction {
        throw WrongStateException("auction $id is closed")
    }
    
    override fun settled(): Auction {
        if (state == open) {
            throw WrongStateException("auction $id not closed")
        }
        
        return copy(state = settled)
    }
    
    override fun settlement(): SettlementInstruction? {
        val winner = winner ?: return null
        
        val commissionCharges = when {
            commission == ZERO -> emptyList()
            else -> listOf(
                Charge(
                    fee = "commission",
                    from = seller,
                    amount = Money(winner.owed * commission, currency).toWholeMinorUnits(DOWN)
                )
            )
        }
        
        val bidCharges = when {
            chargePerBid == ZERO -> emptyList()
            else -> bids
                .groupingBy { it.buyer }
                .eachCount()
                .map { (buyer, count) ->
                    Charge(
                        fee = "bids",
                        from = buyer,
                        unit = Money(chargePerBid, currency),
                        quantity = count,
                        total = Money(chargePerBid * count, currency).toWholeMinorUnits(UP)
                    )
                }
                .sortedBy { it.from.value }
        }
        
        return SettlementInstruction(
            order = OrderId(id),
            collect = Collection(
                from = winner.winner,
                to = seller,
                amount = Money(winner.owed, currency).toWholeMinorUnits(UP)
            ),
            charges = commissionCharges + bidCharges
        )
    }
}

fun newAuction(
    rules: AuctionRules,
    id: AuctionId,
    seller: UserId,
    description: String,
    currency: Currency,
    reserve: MonetaryAmount,
    commission: MonetaryAmount,
    chargePerBid: MonetaryAmount,
) = OpenAuction(
    rules = rules,
    id = id,
    seller = seller,
    description = description,
    currency = currency,
    reserve = reserve,
    commission = commission,
    chargePerBid = chargePerBid,
    state = open,
    bids = emptyList(),
    winner = null
)
