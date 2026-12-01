package dev.ashenarx.git.master.ui

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.awt.Dimension

class PopupSizeTest {

    @Test
    fun `size follows an ordinary IDE window`() {
        assertEquals(Dimension(440, 380), popupSizeFor(Dimension(1280, 720)))
        assertEquals(Dimension(480, 450), popupSizeFor(Dimension(1440, 900)))
        assertEquals(Dimension(640, 540), popupSizeFor(Dimension(1920, 1080)))
    }

    @Test
    fun `size is capped on a large IDE window`() {
        assertEquals(Dimension(760, 680), popupSizeFor(Dimension(2560, 1440)))
    }

    @Test
    fun `size keeps margins in a small IDE window`() {
        assertEquals(Dimension(336, 296), popupSizeFor(Dimension(400, 360)))
    }
}
