package com.example.cashbookbd

import com.example.cashbookbd.core.ServerConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ServerConfigTest {
    @Test fun normalize() {
        assertEquals("https://aft.cashbookbd.com/api/", ServerConfig.normalize(" AFT "))
        assertEquals("https://aft.cashbookbd.com/api/", ServerConfig.normalize("https://AFT.cashbookbd.com"))
        assertEquals("https://x.com/api/", ServerConfig.normalize("x.com/api"))
        assertNull(ServerConfig.normalize(""))
        assertNull(ServerConfig.normalize("ftp://x.com"))
    }
}
