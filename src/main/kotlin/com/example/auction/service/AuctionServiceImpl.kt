package com.example.auction.service

import com.example.auction.model.Auction
import com.example.auction.model.AuctionId
import com.example.auction.model.BlindAuction
import com.example.auction.model.ClosedAuction
import com.example.auction.model.MonetaryAmount
import com.example.auction.model.MonetaryAmount.Companion.ZERO
import com.example.auction.model.Money
import com.example.auction.model.OpenAuction
import com.example.auction.model.ReverseAuction
import com.example.auction.model.VickreyAuction
import com.example.auction.repository.AuctionRepository
import com.example.pii.UserIdValidator
import dev.forkhandles.result4k.asFailure
import dev.forkhandles.result4k.asSuccess
import dev.forkhandles.result4k.begin
import dev.forkhandles.result4k.filterNotNull
import dev.forkhandles.result4k.flatMap
import dev.forkhandles.result4k.map
import dev.forkhandles.result4k.orThrow
import dev.forkhandles.result4k.rejectIf
import org.springframework.dao.ConcurrencyFailureException
import org.springframework.retry.annotation.Backoff
import org.springframework.retry.annotation.Retryable
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Isolation.SERIALIZABLE
import org.springframework.transaction.annotation.Transactional
import java.math.RoundingMode.DOWN
import java.math.RoundingMode.UP
import kotlin.annotation.AnnotationRetention.RUNTIME


@Retention(RUNTIME)
@Transactional(isolation = SERIALIZABLE)
@Retryable(
    // Spring does not make it easy to implement serialisable transactions!
    retryFor = [ConcurrencyFailureException::class],
    exceptionExpression = """
        cause instanceof T(java.sql.SQLTransactionRollbackException)
        and cause.SQLState == '40001'
        """,
    maxAttempts = 10,
    backoff = Backoff(delay = 100, maxDelay = 2000, multiplier = 1.5, random = true)
)
annotation class ApiTransaction


@Component
class AuctionServiceImpl(
    private val repository: AuctionRepository,
    private val piiVault: UserIdValidator
) : AuctionService {
    @ApiTransaction
    override fun listAuctions(count: Int, after: AuctionId): List<AuctionSummary> {
        checkCount(count)
        return repository.listOpenAuctions(count, after)
            .map { it.summarise() }
    }
    
    @ApiTransaction
    override fun createAuction(rq: CreateAuctionRequest): AuctionId {
        if (!piiVault.isValid(rq.seller)) {
            throw BadRequest("invalid user id ${rq.seller}")
        }
        
        val auction = newAuction(rq)
        repository.addAuction(auction)
        return auction.id
    }
    
    private fun newAuction(rq: CreateAuctionRequest) = when (rq) {
        is CreateBlindAuctionRequest -> newAuction(rq)
        is CreateVickreyAuctionRequest -> newAuction(rq)
        is CreateReverseAuctionRequest -> newAuction(rq)
    }
    
    private fun newAuction(rq: CreateBlindAuctionRequest): Auction {
        checkPositiveAmount(rq.reserve.amount, "reserve")
        checkWholeMinorUnits(rq.reserve, "reserve")
        checkPositiveAmount(rq.commission, "commission")
        
        return BlindAuction(
            id = AuctionId.mint(),
            seller = rq.seller,
            description = rq.description,
            currency = rq.reserve.currency,
            reserve = rq.reserve.amount,
            commission = rq.commission,
        )
    }
    
    private fun newAuction(rq: CreateVickreyAuctionRequest): Auction {
        checkPositiveAmount(rq.reserve.amount, "reserve")
        checkWholeMinorUnits(rq.reserve, "reserve")
        checkPositiveAmount(rq.commission, "commission")
        
        return VickreyAuction(
            id = AuctionId.mint(),
            seller = rq.seller,
            description = rq.description,
            currency = rq.reserve.currency,
            reserve = rq.reserve.amount,
            commission = rq.commission,
        )
    }
    
    private fun newAuction(rq: CreateReverseAuctionRequest): Auction {
        checkPositiveAmount(rq.reserve.amount, "reserve")
        checkWholeMinorUnits(rq.reserve, "reserve")
        checkPositiveAmount(rq.chargePerBid.amount, "charge per bid")
        
        if (rq.reserve.currency != rq.chargePerBid.currency) {
            throw BadRequest("reserve and charge-per-bid must have same currency")
        }
        
        return ReverseAuction(
            id = AuctionId.mint(),
            seller = rq.seller,
            description = rq.description,
            currency = rq.reserve.currency,
            reserve = rq.reserve.amount,
            commission = ZERO,
            chargePerBid = rq.chargePerBid.amount,
        )
    }
    
    @ApiTransaction
    override fun placeBid(auctionId: AuctionId, bid: BidRequest) {
        val auction = begin
            .rejectIf(!piiVault.isValid(bid.buyer)) { BadRequest("invalid user id ${bid.buyer}") }
            .flatMap { loadAuction(auctionId) }
            .flatMap { auction ->
                when (auction) {
                    is OpenAuction -> {
                        when {
                            bid.buyer == auction.seller -> {
                                BadRequest("shill bidding detected by ${auction.seller}").asFailure()
                            }
                            
                            bid.amount.currency != auction.currency -> {
                                BadRequest("bid in wrong currency, should be ${auction.currency}").asFailure()
                            }
                            
                            bid.amount.amount == ZERO -> {
                                BadRequest("zero bid").asFailure()
                            }
                            
                            else -> {
                                auction.placeBid(bid.buyer, bid.amount)
                                    .also { repository.updateAuction(it) }
                                    .asSuccess()
                            }
                        }
                    }
                    
                    is ClosedAuction ->
                        WrongState("auction $auctionId is closed").asFailure()
                }
            }
            .orThrow()
    }
    
    @ApiTransaction
    override fun closeAuction(auctionId: AuctionId): AuctionResult =
        loadAuction(auctionId)
            .flatMap { loaded ->
                when (loaded) {
                    is OpenAuction ->
                        loaded.closed()
                            .also { repository.updateAuction(it) }
                            .asSuccess()
                    
                    is ClosedAuction ->
                        WrongState("auction $auctionId is already closed").asFailure()
                }
            }
            .map { auction ->
                when (val result = auction.winner) {
                    null -> Passed
                    else -> Sold(
                        result.winner,
                        Money(result.owed, auction.currency).toWholeMinorUnits(UP)
                    )
                }
            }
            .orThrow()
    
    private fun loadAuction(auctionId: AuctionId): Fallible<Auction> =
        repository.getAuction(auctionId).asSuccess()
            .filterNotNull { NotFound("no auction found with id $auctionId") }
}

private fun checkCount(count: Int) {
    if (count <= 0) {
        throw BadRequest("count must greater than zero")
    }
}

private fun checkPositiveAmount(amount: MonetaryAmount, description: String) {
    if (amount < ZERO) {
        throw BadRequest("$description amount cannot be negative")
    }
}

private fun checkWholeMinorUnits(money: Money, description: String) {
    if (money.amount != money.amount.withScale(money.currency.defaultFractionDigits, DOWN)) {
        throw BadRequest("$description cannot have fractional minor currency units")
    }
}


fun Auction.summarise() = AuctionSummary(
    id = id,
    rules = rules,
    seller = seller,
    description = description,
    currency = currency,
    reserve = Money(reserve, currency),
    commission = commission,
    chargePerBid = Money(chargePerBid, currency)
)
