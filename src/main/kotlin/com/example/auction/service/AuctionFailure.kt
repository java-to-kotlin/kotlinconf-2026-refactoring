package com.example.auction.service

sealed class AuctionFailure(message: String, cause: Throwable? = null) :
    RuntimeException(message, cause)

