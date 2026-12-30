package app.imagescrambler.algorithm

/**
 * Gilbert generalized Hilbert curve pixel permutation used by the public
 * 小番茄 Web reference implementation.
 *
 * Mapping:
 *   scrambled[curve[(i + offset) % N]] = source[curve[i]]
 *   restored[curve[i]] = scrambled[curve[(i + offset) % N]]
 *
 * This is a reversible permutation. Exact interoperability still requires
 * golden-vector comparison against the reference implementation.
 */
object GilbertScrambler {
    private const val GOLDEN_RATIO_CONJUGATE = 0.6180339887498949

    fun transformPixels(source: IntArray, width: Int, height: Int, scramble: Boolean): IntArray {
        require(width > 0 && height > 0) { "Image dimensions must be positive" }
        require(source.size == width * height) { "Pixel count does not match dimensions" }

        val curve = gilbert2d(width, height)
        val count = source.size
        val offset = kotlin.math.floor(GOLDEN_RATIO_CONJUGATE * count + 0.5).toInt()
        val output = IntArray(count)

        for (i in 0 until count) {
            val oldPosition = curve[i]
            val newPosition = curve[(i + offset) % count]
            if (scramble) output[newPosition] = source[oldPosition]
            else output[oldPosition] = source[newPosition]
        }
        return output
    }

    /** Returns flattened row-major pixel indices in Gilbert traversal order. */
    internal fun gilbert2d(width: Int, height: Int): IntArray {
        require(width > 0 && height > 0)
        val result = IntArray(width * height)
        var cursor = 0
        fun push(x: Int, y: Int) {
            require(x in 0 until width && y in 0 until height) { "Gilbert curve escaped image bounds" }
            result[cursor++] = y * width + x
        }
        if (width >= height) generate2d(0, 0, width, 0, 0, height, ::push)
        else generate2d(0, 0, 0, height, width, 0, ::push)
        check(cursor == width * height) { "Gilbert curve did not cover every pixel" }
        return result
    }

    private fun generate2d(
        x: Int, y: Int, ax: Int, ay: Int, bx: Int, by: Int,
        push: (Int, Int) -> Unit
    ) {
        val w = kotlin.math.abs(ax + ay)
        val h = kotlin.math.abs(bx + by)
        val dax = ax.compareTo(0)
        val day = ay.compareTo(0)
        val dbx = bx.compareTo(0)
        val dby = by.compareTo(0)

        if (h == 1) {
            var px = x
            var py = y
            repeat(w) { push(px, py); px += dax; py += day }
            return
        }
        if (w == 1) {
            var px = x
            var py = y
            repeat(h) { push(px, py); px += dbx; py += dby }
            return
        }

        var ax2 = kotlin.math.floor(ax / 2.0).toInt()
        var ay2 = kotlin.math.floor(ay / 2.0).toInt()
        var bx2 = kotlin.math.floor(bx / 2.0).toInt()
        var by2 = kotlin.math.floor(by / 2.0).toInt()
        val w2 = kotlin.math.abs(ax2 + ay2)
        val h2 = kotlin.math.abs(bx2 + by2)

        if (2 * w > 3 * h) {
            if ((w2 % 2 != 0) && (w > 2)) { ax2 += dax; ay2 += day }
            generate2d(x, y, ax2, ay2, bx, by, push)
            generate2d(x + ax2, y + ay2, ax - ax2, ay - ay2, bx, by, push)
        } else {
            if ((h2 % 2 != 0) && (h > 2)) { bx2 += dbx; by2 += dby }
            generate2d(x, y, bx2, by2, ax2, ay2, push)
            generate2d(x + bx2, y + by2, ax, ay, bx - bx2, by - by2, push)
            generate2d(
                x + (ax - dax) + (bx2 - dbx),
                y + (ay - day) + (by2 - dby),
                -bx2, -by2, -(ax - ax2), -(ay - ay2), push
            )
        }
    }
}
