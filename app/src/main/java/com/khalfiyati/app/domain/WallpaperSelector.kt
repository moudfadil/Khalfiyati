package com.khalfiyati.app.domain

import com.khalfiyati.app.domain.model.RotationOrder
import kotlin.random.Random

object WallpaperSelector {

    /**
     * Picks the next index in [0, size) respecting [order] and avoiding immediate repeats when [size] > 1.
     */
    fun pickNextIndex(
        size: Int,
        lastIndex: Int,
        order: RotationOrder,
        random: Random = Random.Default
    ): Int {
        if (size <= 0) return -1
        if (size == 1) return 0

        return when (order) {
            RotationOrder.SEQUENTIAL -> (lastIndex + 1).mod(size)
            RotationOrder.RANDOM -> {
                val safeLast = if (lastIndex in 0 until size) lastIndex else -1
                if (safeLast == -1) {
                    random.nextInt(size)
                } else {
                    val candidate = random.nextInt(size - 1)
                    if (candidate >= safeLast) candidate + 1 else candidate
                }
            }
        }
    }
}
