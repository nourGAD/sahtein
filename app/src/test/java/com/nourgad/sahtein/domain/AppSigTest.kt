package com.nourgad.sahtein.domain

import com.nourgad.sahtein.shared.AppSig
import org.junit.Assert.assertEquals
import org.junit.Test

class AppSigTest {
    @Test fun matchesServerHmac() {
        assertEquals("5bdcc146bf60754e6a042426089575c7", AppSig.signWith("Jefe", "what do ya want for nothing?"))
        assertEquals(AppSig.sign("123e4567-e89b-42d3-a456-426614174000"), AppSig.sign("123E4567-E89B-42D3-A456-426614174000"))
    }
}
