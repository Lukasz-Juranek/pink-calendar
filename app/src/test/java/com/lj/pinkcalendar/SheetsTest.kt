package com.lj.pinkcalendar

import androidx.compose.ui.test.*
import org.junit.Assert.*
import org.junit.Test

class SheetsTest : Screens() {
    @Test fun history() { sheet { History(Cycles(Store.data, today)) {} }; save("13-history") }
    @Test fun symptoms() { sheet { TileEditor(Tile.SYMPTOMS, today) {} }; save("18-symptoms") }
    @Test fun legend() { sheet { Legend() }; save("14-legend") }

    @Test fun search() {
        sheet { Search {} }
        rule.onNode(hasSetTextAction()).performTextInput("anią")
        rule.onNodeWithText("27 listopada 2026").assertExists()
        save("15-search")
    }

    @Test fun noticesAreMarkedRead() {
        assertEquals(1, notices(Cycles(Store.data, today)).size)
        sheet { NoticeList(Cycles(Store.data, today)) }
        assertEquals(notices(Cycles(Store.data, today)).map { it.key }, Store.data.seen)
        save("16-notices")
    }
}
