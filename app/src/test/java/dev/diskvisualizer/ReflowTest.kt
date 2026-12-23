package dev.diskvisualizer

import dev.diskvisualizer.ui.reflow
import org.junit.Assert.assertEquals
import org.junit.Test

class ReflowTest {
    @Test
    fun joinsWrappedLinesAndKeepsParagraphs() {
        assertEquals("MIT License\n\nTHE SOFTWARE IS\n\nend", reflow("MIT License\n\n   THE SOFTWARE\n   IS\n \n\nend\n"))
    }
}
