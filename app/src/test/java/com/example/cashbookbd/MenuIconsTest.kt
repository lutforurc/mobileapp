package com.example.cashbookbd

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.PriceChange
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.PriceCheck
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.ImportExport
import androidx.compose.material.icons.filled.RemoveShoppingCart
import androidx.compose.material.icons.automirrored.filled.AssignmentReturn
import com.example.cashbookbd.ui.components.MenuIcons
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class MenuIconsTest {
    @Test fun picksByKeyword() {
        assertSame(Icons.Filled.AccountBalance, MenuIcons.forTitle("Bank Book"))
        assertSame(Icons.Filled.People, MenuIcons.forTitle("Customer List"))
        assertSame(Icons.Filled.PointOfSale, MenuIcons.forTitle("Sales Report"))
    }

    @Test fun returnsHaveTheirOwnGlyphs() {
        assertSame(Icons.AutoMirrored.Filled.AssignmentReturn, MenuIcons.forTitle("Sales Return"))
        assertSame(Icons.Filled.RemoveShoppingCart, MenuIcons.forTitle("Purchase Return"))
        assertSame(Icons.Filled.Replay, MenuIcons.forTitle("Return List"))
    }

    @Test fun inOut() = assertSame(Icons.Filled.ImportExport, MenuIcons.forTitle("In Out"))

    @Test fun auditAndReferrers() {
        assertSame(Icons.Filled.Policy, MenuIcons.forTitle("Audit Trail"))
        assertSame(Icons.Filled.Handshake, MenuIcons.forTitle("Referrers"))
    }

    @Test fun profitStatementsDiffer() {
        assertSame(Icons.Filled.QueryStats, MenuIcons.forTitle("Product Profit Loss"))
        assertSame(Icons.Filled.PriceCheck, MenuIcons.forTitle("Invoice Wise Profit"))
        assertSame(Icons.AutoMirrored.Filled.TrendingUp, MenuIcons.forTitle("Profit Loss"))
    }

    @Test fun trialBalances() {
        assertSame(Icons.AutoMirrored.Filled.FormatListBulleted, MenuIcons.forTitle("Trial Balance Details"))
        assertSame(Icons.Filled.Balance, MenuIcons.forTitle("Trial Balance"))
    }

    @Test fun softwareInfoAndAveragePrice() {
        assertSame(Icons.Filled.Computer, MenuIcons.forTitle("Software Information"))
        assertSame(Icons.Filled.PriceChange, MenuIcons.forTitle("Average Price"))
    }

    @Test fun unknownIsNull() = assertNull(MenuIcons.forTitle("zzz"))
}
