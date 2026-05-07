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
    val settings: AuctionSettings
    
    val rules: AuctionRules get() = settings.rules
    val seller: UserId get() = settings.seller
    val description: String get() = settings.description
    val currency: Currency get() = settings.currency
    val reserve: MonetaryAmount get() = settings.reserve
    val commission: MonetaryAmount get() = settings.commission
    val chargePerBid: MonetaryAmount get() = settings.chargePerBid
    val id: AuctionId get() = settings.id
    
    val state: AuctionState
    val bids: List<Bid>
    val winner: AuctionWinner?
    
    fun placeBid(buyer: UserId, bid: Money): Auction
    fun closed(): Auction
    fun settled(): Auction
    fun settlement(): SettlementInstruction?
}

data class AuctionSettings(
    val rules: AuctionRules,
    val id: AuctionId,
    val seller: UserId,
    val description: String,
    val currency: Currency,
    val reserve: MonetaryAmount,
    val commission: MonetaryAmount,
    val chargePerBid: MonetaryAmount
)

data class OpenAuction(
    override val settings: AuctionSettings,
    override val state: AuctionState,
    override val bids: List<Bid>,
    override val winner: AuctionWinner?
) : Auction {
    init {
        require(state == open) { "invalid state $state" }
    }
    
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
        
        return ClosedAuction(settings, closed, bids, rules.decideWinner(this))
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
    override val settings: AuctionSettings,
    override val state: AuctionState,
    override val bids: List<Bid>,
    override val winner: AuctionWinner?
) : Auction {
    override fun placeBid(buyer: UserId, bid: Money): Auction {
        throw WrongStateException("auction $id is closed")
    }
    
    override fun closed(): Auction {
        throw WrongStateException("auction $id is already closed")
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
    
    override fun settled(): Auction {
        return copy(state = settled)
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
    settings = AuctionSettings(
        rules = rules,
        id = id,
        seller = seller,
        description = description,
        currency = currency,
        reserve = reserve,
        commission = commission,
        chargePerBid = chargePerBid
    ),
    state = open,
    bids = emptyList(),
    winner = null
)
