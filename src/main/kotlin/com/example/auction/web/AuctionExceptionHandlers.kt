package com.example.auction.web

import com.example.auction.service.BadRequest
import com.example.auction.service.NotFound
import com.example.auction.service.WrongState
import org.springframework.http.HttpStatus.BAD_REQUEST
import org.springframework.http.HttpStatus.CONFLICT
import org.springframework.http.HttpStatus.NOT_FOUND
import org.springframework.http.ProblemDetail
import org.springframework.web.bind.annotation.ControllerAdvice
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.ResponseBody
import org.springframework.web.bind.annotation.ResponseStatus

@ControllerAdvice
class AuctionExceptionHandlers {
    @ExceptionHandler(BadRequest::class)
    @ResponseStatus(BAD_REQUEST)
    @ResponseBody
    fun handle(e: BadRequest) =
        ProblemDetail.forStatusAndDetail(BAD_REQUEST, e.message)
    
    @ExceptionHandler(NotFound::class)
    @ResponseStatus(NOT_FOUND)
    @ResponseBody
    fun handle(e: NotFound) =
        ProblemDetail.forStatusAndDetail(NOT_FOUND, e.message)
    
    @ExceptionHandler(WrongState::class)
    @ResponseStatus(CONFLICT)
    @ResponseBody
    fun handle(e: WrongState) =
        ProblemDetail.forStatusAndDetail(CONFLICT, e.message)
}