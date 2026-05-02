package com.example.auction.service

import com.example.auction.model.Auction
import com.example.auction.model.AuctionId
import com.example.auction.model.BadRequestException
import com.example.auction.model.BlindAuction
import com.example.auction.model.ClosedAuction
import com.example.auction.model.MonetaryAmount
import com.example.auction.model.MonetaryAmount.Companion.ZERO
import com.example.auction.model.Money
import com.example.auction.model.OpenAuction
import com.example.auction.model.ReverseAuction
import com.example.auction.model.VickreyAuction
import com.example.auction.model.WrongStateException
import com.example.auction.repository.AuctionRepository
import com.example.pii.UserIdValidator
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
            throw BadRequestException("invalid user id ${rq.seller}")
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
            throw BadRequestException("reserve and charge-per-bid must have same currency")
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
        if (!piiVault.isValid(bid.buyer)) {
            throw BadRequestException("invalid user id ${bid.buyer}")
        }
        
        when (val auction = loadAuction(auctionId)) {
            is OpenAuction -> {
                if (bid.buyer == auction.seller) {
                    throw BadRequestException("shill bidding detected by ${auction.seller}")
                }
                if (bid.amount.currency != auction.currency) {
                    throw BadRequestException("bid in wrong currency, should be ${auction.currency}")
                }
                if (bid.amount.amount == ZERO) {
                    throw BadRequestException("zero bid")
                }
                
                auction.placeBid(bid.buyer, bid.amount)
                    .also { repository.updateAuction(it) }
            }
            
            is ClosedAuction ->
                throw WrongStateException("auction $auctionId is closed")
        }
    }
    
    @ApiTransaction
    override fun closeAuction(auctionId: AuctionId): AuctionResult {
        val auction = when (val loaded = loadAuction(auctionId)) {
            is OpenAuction ->
                loaded.closed()
                    .also { repository.updateAuction(it) }
            is ClosedAuction ->
                throw WrongStateException("auction $auctionId is already closed")
        }
        
        return when (val result = auction.winner) {
            null -> Passed
            else -> Sold(
                result.winner,
                Money(result.owed, auction.currency).toWholeMinorUnits(UP)
            )
        }
    }
    
    private fun loadAuction(auctionId: AuctionId): Auction {
        return repository.getAuction(auctionId)
            ?: throw NotFoundException("no auction found with id $auctionId")
    }
}

private fun checkCount(count: Int) {
    if (count <= 0) {
        throw BadRequestException("count must greater than zero")
    }
}

private fun checkPositiveAmount(amount: MonetaryAmount, description: String) {
    if (amount < ZERO) {
        throw BadRequestException("$description amount cannot be negative")
    }
}

private fun checkWholeMinorUnits(money: Money, description: String) {
    if (money.amount != money.amount.withScale(money.currency.defaultFractionDigits, DOWN)) {
        throw BadRequestException("$description cannot have fractional minor currency units")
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
