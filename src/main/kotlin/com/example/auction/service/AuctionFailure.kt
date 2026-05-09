package com.example.auction.service

sealed class AuctionFailure(message: String, cause: Throwable? = null) :
    RuntimeException(message, cause)

class BadRequest(message: String, cause: Throwable? = null) :
    AuctionFailure(message, cause)

class NotFound(message: String, cause: Throwable? = null) :
    AuctionFailure(message, cause)

class WrongState(message: String, cause: Throwable? = null) :
    AuctionFailure(message, cause)
