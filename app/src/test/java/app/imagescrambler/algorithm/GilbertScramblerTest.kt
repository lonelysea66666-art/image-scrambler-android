package app.imagescrambler.algorithm

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class GilbertScramblerTest {
    @Test fun curveCoversEveryPixelExactlyOnceForVariousShapes() {
        val sizes = listOf(1 to 1, 1 to 9, 11 to 1, 2 to 7, 7 to 2, 3 to 5, 5 to 3, 16 to 16, 31 to 19)
        for ((w, h) in sizes) {
            val curve = GilbertScrambler.gilbert2d(w, h)
            assertEquals(w * h, curve.size)
            assertEquals(w * h, curve.toSet().size)
            assertEquals((0 until w * h).toSet(), curve.toSet())
        }
    }

    @Test fun scrambleThenUnscrambleIsLossless() {
        for ((w, h) in listOf(1 to 1, 2 to 7, 7 to 2, 3 to 5, 32 to 21)) {
            val input = IntArray(w * h) { i -> (i * 7919) xor 0xFF00AA55.toInt() }
            val scrambled = GilbertScrambler.transformPixels(input, w, h, true)
            val restored = GilbertScrambler.transformPixels(scrambled, w, h, false)
            assertArrayEquals(input, restored)
        }
    }
}
