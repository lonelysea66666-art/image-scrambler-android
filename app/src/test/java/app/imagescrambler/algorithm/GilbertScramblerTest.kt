package app.imagescrambler.algorithm

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class GilbertScramblerTest {
    @Test fun curveCoversEveryPixelExactlyOnceForVariousShapes() {
        val sizes = listOf(1 to 1, 1 to 9, 11 to 1, 2 to 7, 7 to 2, 3 to 5, 5 to 3, 16 to 16, 31 to 19, 101 to 37)
        for ((w, h) in sizes) {
            val curve = GilbertScrambler.gilbert2d(w, h)
            assertEquals(w * h, curve.size)
            assertEquals(w * h, curve.toSet().size)
            assertEquals((0 until w * h).toSet(), curve.toSet())
        }
    }

    @Test fun scrambleThenUnscrambleIsLosslessForSeveralKeys() {
        for (key in listOf(0.1, 0.618, 0.666, 1.0, 1.234, 1.618)) {
            for ((w, h) in listOf(1 to 1, 2 to 7, 7 to 2, 3 to 5, 32 to 21)) {
                val input = IntArray(w * h) { i -> (i * 7919) xor 0xFF00AA55.toInt() }
                val scrambled = GilbertScrambler.transformPixels(input, w, h, true, key)
                val restored = GilbertScrambler.transformPixels(scrambled, w, h, false, key)
                assertArrayEquals(input, restored)
            }
        }
    }

    @Test fun differentKeysProduceDifferentMappings() {
        val input = IntArray(100) { it }
        assertNotEquals(
            GilbertScrambler.transformPixels(input, 10, 10, true, 1.0).toList(),
            GilbertScrambler.transformPixels(input, 10, 10, true, 0.666).toList()
        )
    }

    @Test fun invalidKeysAreRejected() {
        val input = IntArray(4)
        assertThrows(IllegalArgumentException::class.java) {
            GilbertScrambler.transformPixels(input, 2, 2, false, 0.0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            GilbertScrambler.transformPixels(input, 2, 2, false, 1.619)
        }
    }
}
