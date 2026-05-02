package com.example.auction.web

import com.example.auction.service.AuctionFailure
import com.example.auction.service.BadRequest
import com.example.auction.service.NotFound
import com.example.auction.service.WrongState
import org.springframework.http.HttpStatus
import org.springframework.http.HttpStatus.BAD_REQUEST
import org.springframework.http.HttpStatus.CONFLICT
import org.springframework.http.HttpStatus.NOT_FOUND
import org.springframework.http.ProblemDetail
import org.springframework.web.bind.annotation.ControllerAdvice
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.ResponseBody

@ControllerAdvice
class AuctionExceptionHandlers {
    @ExceptionHandler(AuctionFailure::class)
    @ResponseBody
    fun handle(e: AuctionFailure) =
        e.toProblemDetail()
}


fun AuctionFailure.toProblemDetail(): ProblemDetail =
    ProblemDetail.forStatusAndDetail(toHttpStatus(), message)

fun AuctionFailure.toHttpStatus(): HttpStatus = when (this) {
    is BadRequest -> BAD_REQUEST
    is NotFound -> NOT_FOUND
    is WrongState -> CONFLICT
}
