package com.example.cashbookbd

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Replay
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

    @Test fun unknownIsNull() = assertNull(MenuIcons.forTitle("zzz"))
}
