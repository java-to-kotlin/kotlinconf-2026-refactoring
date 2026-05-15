package com.example.auction

import com.example.auction.model.AuctionId
import kotlin.test.Test
import kotlin.test.assertTrue

class AuctionIdOrderingTest {
    @Test
    fun `ordering of ids`() {
        val minted = AuctionId.mint()
        val startOfTestSet = AuctionId("test:")
        
        assertTrue(minted < startOfTestSet,
            "$minted should be less than $startOfTestSet")
    }
}