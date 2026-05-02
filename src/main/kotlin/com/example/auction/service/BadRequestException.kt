package com.example.auction.service


class BadRequestException(message: String, cause: Throwable? = null) :
    Exception(message, cause)