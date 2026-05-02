package com.example.auction.service

sealed class AuctionFailure(message: String, cause: Throwable? = null) :
    RuntimeException(message, cause)

class BadRequestException(message: String, cause: Throwable? = null) :
    AuctionFailure(message, cause)

class NotFoundException(message: String, cause: Throwable? = null) :
    AuctionFailure(message, cause)

class WrongStateException(message: String, cause: Throwable? = null) :
    AuctionFailure(message, cause)
