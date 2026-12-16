package com.parcha.spoilnot.feature.household.domain

import kotlin.math.abs
import kotlin.math.max

/**
 * Pure client-side QR code encoder (ISO/IEC 18004, Versions 1–5, ECC Level L, Byte mode).
 * Used for Household invite links with zero external services or extra dependencies.
 */
data class QrMatrix(val size: Int, val modules: BooleanArray) {
    fun isDark(row: Int, col: Int): Boolean = modules[row * size + col]

    override fun equals(other: Any?): Boolean =
        other is QrMatrix && size == other.size && modules.contentEquals(other.modules)

    override fun hashCode(): Int = 31 * size + modules.contentHashCode()
}

object QrCode {
    private data class VersionSpec(
        val version: Int,
        val size: Int,
        val dataCodewords: Int,
        val eccCodewords: Int,
        val align: IntArray,
    )

    private val VERSIONS = listOf(
        VersionSpec(1, 21, 19, 7, intArrayOf()),
        VersionSpec(2, 25, 34, 10, intArrayOf(6, 18)),
        VersionSpec(3, 29, 55, 15, intArrayOf(6, 22)),
        VersionSpec(4, 33, 80, 20, intArrayOf(6, 26)),
        VersionSpec(5, 37, 108, 26, intArrayOf(6, 30)),
    )

    private val GF_EXP = IntArray(512)
    private val GF_LOG = IntArray(256)

    init {
        var x = 1
        for (i in 0 until 255) {
            GF_EXP[i] = x
            GF_LOG[x] = i
            x = x shl 1
            if ((x and 0x100) != 0) x = x xor 0x11d
        }
        for (i in 255 until 512) GF_EXP[i] = GF_EXP[i - 255]
    }

    private fun gfMul(a: Int, b: Int): Int = if (a == 0 || b == 0) 0 else GF_EXP[GF_LOG[a] + GF_LOG[b]]

    private fun rsGenerator(degree: Int): IntArray {
        var poly = intArrayOf(1)
        for (i in 0 until degree) {
            val next = IntArray(poly.size + 1)
            val factor = GF_EXP[i]
            for (j in poly.indices) {
                next[j] = next[j] xor poly[j]
                next[j + 1] = next[j + 1] xor gfMul(poly[j], factor)
            }
            poly = next
        }
        return poly
    }

    private fun rsRemainder(data: IntArray, eccLen: Int): IntArray {
        val gen = rsGenerator(eccLen)
        val rem = IntArray(eccLen)
        for (byte in data) {
            val factor = byte xor rem[0]
            for (i in 0 until eccLen - 1) rem[i] = rem[i + 1]
            rem[eccLen - 1] = 0
            for (i in 0 until eccLen) rem[i] = rem[i] xor gfMul(gen[i + 1], factor)
        }
        return rem
    }

    private fun formatBits(mask: Int): Int {
        val data = (0b01 shl 3) or mask
        var rem = data shl 10
        for (i in 14 downTo 10) {
            if (((rem shr i) and 1) != 0) rem = rem xor (0x537 shl (i - 10))
        }
        return ((data shl 10) or rem) xor 0x5412
    }

    private fun maskBit(mask: Int, r: Int, c: Int): Boolean = when (mask) {
        0 -> (r + c) % 2 == 0
        1 -> r % 2 == 0
        2 -> c % 3 == 0
        3 -> (r + c) % 3 == 0
        4 -> ((r / 2) + (c / 3)) % 2 == 0
        5 -> ((r * c) % 2) + ((r * c) % 3) == 0
        6 -> (((r * c) % 2) + ((r * c) % 3)) % 2 == 0
        else -> (((r + c) % 2) + ((r * c) % 3)) % 2 == 0
    }

    private fun penalty(modules: BooleanArray, size: Int): Int {
        var score = 0
        fun at(r: Int, c: Int) = modules[r * size + c]
        for (r in 0 until size) {
            var run = 1
            for (c in 1 until size) {
                if (at(r, c) == at(r, c - 1)) {
                    run++
                    if (run == 5) {
                        score += 3
                    } else if (run > 5) {
                        score += 1
                    }
                } else {
                    run = 1
                }
            }
        }
        for (c in 0 until size) {
            var run = 1
            for (r in 1 until size) {
                if (at(r, c) == at(r - 1, c)) {
                    run++
                    if (run == 5) {
                        score += 3
                    } else if (run > 5) {
                        score += 1
                    }
                } else {
                    run = 1
                }
            }
        }
        for (r in 0 until size - 1) {
            for (c in 0 until size - 1) {
                val v = at(r, c)
                if (v == at(r, c + 1) && v == at(r + 1, c) && v == at(r + 1, c + 1)) score += 3
            }
        }
        val dark = modules.count { it }
        val pct = (dark * 100.0) / (size * size)
        score += (abs(pct - 50.0) / 5.0).toInt() * 10
        return score
    }

    /** Encodes UTF-8 [text] (up to 106 bytes) into a QR matrix (Versions 1–5, ECC Level L). */
    fun encode(text: String): QrMatrix {
        val bytes = text.encodeToByteArray()
        val spec = VERSIONS.firstOrNull { bytes.size + 2 <= it.dataCodewords }
            ?: throw IllegalArgumentException("QR text too long (${bytes.size} bytes)")

        val bits = mutableListOf<Int>()
        fun pushBits(value: Int, len: Int) {
            for (i in len - 1 downTo 0) bits.add((value shr i) and 1)
        }
        pushBits(0b0100, 4)
        pushBits(bytes.size, 8)
        for (b in bytes) pushBits(b.toInt() and 0xFF, 8)
        val capBits = spec.dataCodewords * 8
        var term = 0
        while (term < 4 && bits.size < capBits) {
            bits.add(0)
            term++
        }
        while (bits.size % 8 != 0) bits.add(0)

        val data = IntArray(spec.dataCodewords)
        val usedBytes = bits.size / 8
        for (i in 0 until usedBytes) {
            var byte = 0
            for (j in 0 until 8) byte = (byte shl 1) or bits[i * 8 + j]
            data[i] = byte
        }
        for (i in usedBytes until spec.dataCodewords) {
            data[i] = if ((i - usedBytes) % 2 == 0) 0xEC else 0x11
        }

        val ecc = rsRemainder(data, spec.eccCodewords)
        val codewords = IntArray(data.size + ecc.size)
        data.copyInto(codewords, 0)
        ecc.copyInto(codewords, data.size)

        val size = spec.size
        val func = BooleanArray(size * size)
        val base = BooleanArray(size * size)
        fun setFn(r: Int, c: Int, dark: Boolean) {
            if (r !in 0 until size || c !in 0 until size) return
            func[r * size + c] = true
            base[r * size + c] = dark
        }

        fun drawFinder(r0: Int, c0: Int) {
            for (dr in -1..7) {
                for (dc in -1..7) {
                    val inOuter = dr in 0..6 && dc in 0..6
                    val dark = inOuter &&
                        (dr == 0 || dr == 6 || dc == 0 || dc == 6 || (dr in 2..4 && dc in 2..4))
                    setFn(r0 + dr, c0 + dc, dark)
                }
            }
        }
        drawFinder(0, 0)
        drawFinder(0, size - 7)
        drawFinder(size - 7, 0)

        for (ar in spec.align) {
            for (ac in spec.align) {
                if ((ar == 6 && ac == 6) || (ar == 6 && ac == size - 7) || (ar == size - 7 && ac == 6)) continue
                for (dr in -2..2) {
                    for (dc in -2..2) {
                        setFn(ar + dr, ac + dc, max(abs(dr), abs(dc)) != 1)
                    }
                }
            }
        }

        for (i in 8 until size - 8) {
            setFn(6, i, i % 2 == 0)
            setFn(i, 6, i % 2 == 0)
        }
        setFn(size - 8, 8, true)

        for (i in 0 until 9) {
            if (i != 6) {
                func[8 * size + i] = true
                func[i * size + 8] = true
            }
        }
        for (i in 0 until 8) {
            func[8 * size + (size - 1 - i)] = true
            func[(size - 1 - i) * size + 8] = true
        }

        var bitIdx = 0
        val totalBits = codewords.size * 8
        var right = size - 1
        while (right >= 1) {
            if (right == 6) right = 5
            val upward = ((right + 1) and 2) == 0
            for (step in 0 until size) {
                val r = if (upward) size - 1 - step else step
                for (dx in 0..1) {
                    val c = right - dx
                    if (func[r * size + c]) continue
                    val bit = if (bitIdx <
                        totalBits
                    ) {
                        ((codewords[bitIdx shr 3] shr (7 - (bitIdx and 7))) and 1) == 1
                    } else {
                        false
                    }
                    bitIdx++
                    base[r * size + c] = bit
                }
            }
            right -= 2
        }

        var bestModules = base
        var bestScore = Int.MAX_VALUE
        for (m in 0 until 8) {
            val candidate = base.copyOf()
            for (r in 0 until size) {
                for (c in 0 until size) {
                    if (!func[r * size + c] && maskBit(m, r, c)) {
                        candidate[r * size + c] = !candidate[r * size + c]
                    }
                }
            }
            val fmt = formatBits(m)
            fun setFmt(r: Int, c: Int, i: Int) {
                candidate[r * size + c] = ((fmt shr i) and 1) == 1
            }
            for (i in 0..5) setFmt(8, i, 14 - i)
            setFmt(8, 7, 8)
            setFmt(8, 8, 7)
            setFmt(7, 8, 6)
            for (i in 0..5) setFmt(5 - i, 8, 5 - i)
            for (i in 0..6) setFmt(size - 1 - i, 8, 14 - i)
            for (i in 0..7) setFmt(8, size - 8 + i, 7 - i)

            val score = penalty(candidate, size)
            if (score < bestScore) {
                bestScore = score
                bestModules = candidate
            }
        }
        return QrMatrix(size, bestModules)
    }
}
