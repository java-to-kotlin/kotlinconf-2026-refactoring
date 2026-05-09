package com.example.auction.service

import dev.forkhandles.result4k.Result

sealed class AuctionFailure(message: String, cause: Throwable? = null) :
    RuntimeException(message, cause)

class BadRequest(message: String, cause: Throwable? = null) :
    AuctionFailure(message, cause)

class NotFound(message: String, cause: Throwable? = null) :
    AuctionFailure(message, cause)

class WrongState(message: String, cause: Throwable? = null) :
    AuctionFailure(message, cause)


typealias Fallible<T> = Result<T, AuctionFailure>
