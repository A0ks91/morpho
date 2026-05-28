package com.morpho.core.parser

object AttrHashIndex {
    private val seeds = intArrayOf(
        0x9e3779b9.toInt(), 0x85ebca6b.toInt(), 0xc2b2ae35.toInt(), 0x3c6ef372.toInt(),
        0x6a09e667.toInt(), 0xbb67ae85.toInt(), 0x2d4c6f5f.toInt(), 0xa54ff53a.toInt(),
        0x510e527f.toInt(), 0x9b05688c.toInt(), 0x1f83d9ab.toInt(), 0x5c4ce6f1.toInt(),
        0x3f0843f2.toInt(), 0x7c3d7f3e.toInt(), 0x9a7d5a1f.toInt(), 0xc3e5d6f7.toInt()
    )

    private const val MASK = 0x0F

    private val knownAttrs = hashSetOf(
        1, 2, 3, 4, 5, 6, 7, 8, 9, 10,
        100, 101, 102, 103, 104,
        200, 201,
        300, 301,
        400, 401, 402, 403,
        500, 501, 502,
        600, 601, 602, 603, 604, 605, 606, 607
    )

    fun index(attrId: Int): Int {
        val h = attrId.toLong() * 0x9e3779b9
        val h2 = (h xor (h shr 16)).toInt()
        return seeds[h2 and MASK]
    }

    fun isKnown(attrId: Int): Boolean = knownAttrs.contains(attrId)

    fun registerCustomAttr(attrId: Int) {
        knownAttrs.add(attrId)
    }
}
