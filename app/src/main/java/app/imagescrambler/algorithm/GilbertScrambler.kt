package app.imagescrambler.algorithm

import kotlin.math.floor

/**
 * Port of jiarandiana0307/PicEncrypt TomatoScramble.
 * Key range follows upstream: 0 < key <= 1.618; default key is 1.0.
 */
object GilbertScrambler {
    private const val GOLDEN_RATIO_CONJUGATE = 0.6180339887498949

    fun transformPixels(
        source: IntArray,
        width: Int,
        height: Int,
        scramble: Boolean,
        key: Double = 1.0
    ): IntArray {
        require(width > 0 && height > 0) { "图片尺寸无效" }
        require(source.size == width * height) { "像素数量与图片尺寸不匹配" }
        require(key.isFinite() && key > 0.0 && key <= 1.618) { "密钥必须大于 0 且不超过 1.618" }

        val count = source.size
        val curve = gilbert2d(width, height)
        // Match Java Math.round used by the upstream PicEncrypt TomatoScramble.
        val offset = floor(GOLDEN_RATIO_CONJUGATE * count * key + 0.5).toInt() % count
        val output = IntArray(count)

        if (scramble) {
            for (i in 0 until count) output[curve[(i + offset) % count]] = source[curve[i]]
        } else {
            for (i in 0 until count) output[curve[i]] = source[curve[(i + offset) % count]]
        }
        return output
    }

    internal fun gilbert2d(width: Int, height: Int): IntArray {
        require(width > 0 && height > 0)
        val result = IntArray(width * height)
        var cursor = 0
        fun push(x: Int, y: Int) {
            check(x in 0 until width && y in 0 until height) { "Gilbert 曲线超出图片边界" }
            check(cursor < result.size) { "Gilbert 曲线产生了重复像素" }
            result[cursor++] = y * width + x
        }
        if (width >= height) generate2d(0, 0, width, 0, 0, height, ::push)
        else generate2d(0, 0, 0, height, width, 0, ::push)
        check(cursor == width * height) { "Gilbert 曲线未覆盖全部像素" }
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

        var ax2 = Math.floorDiv(ax, 2)
        var ay2 = Math.floorDiv(ay, 2)
        var bx2 = Math.floorDiv(bx, 2)
        var by2 = Math.floorDiv(by, 2)
        val w2 = kotlin.math.abs(ax2 + ay2)
        val h2 = kotlin.math.abs(bx2 + by2)

        if (2 * w > 3 * h) {
            if ((w2 % 2 != 0) && w > 2) { ax2 += dax; ay2 += day }
            generate2d(x, y, ax2, ay2, bx, by, push)
            generate2d(x + ax2, y + ay2, ax - ax2, ay - ay2, bx, by, push)
        } else {
            if ((h2 % 2 != 0) && h > 2) { bx2 += dbx; by2 += dby }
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
