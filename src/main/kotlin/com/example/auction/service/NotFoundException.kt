package com.example.auction.service

class NotFoundException(
    message: String,
    cause: Throwable? = null
) : AuctionFailure(message, cause)
