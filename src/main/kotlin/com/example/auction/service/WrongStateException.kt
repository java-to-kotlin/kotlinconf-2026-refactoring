package com.example.auction.service

class WrongStateException(message: String, cause: Throwable? = null) :
    AuctionFailure(message, cause)