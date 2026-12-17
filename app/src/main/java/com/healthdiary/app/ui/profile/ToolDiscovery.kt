package com.healthdiary.app.ui.profile

/** Deterministic daily batches  No reshuffle while a page recomposes */
internal fun discoveryBatch(ids: List<String>, favorites: Set<String>, day: Long, batch: Int, size: Int = 3): List<String> {
    val pool = ids.distinct().filter { it !in favorites }
    if (pool.isEmpty() || size <= 0) return emptyList()
    val offset = Math.floorMod(Math.floorMod(day, pool.size.toLong()) + batch.toLong() * size, pool.size.toLong()).toInt()
    return (0 until minOf(size, pool.size)).map { pool[(offset + it) % pool.size] }
}

/** Saved choices remain stable when the day, favorites or catalogue order changes. */
internal fun discoverySelection(ids: List<String>, favorites: Set<String>, saved: List<String>?): List<String> {
    val known = ids.distinct()
    val chosen = saved.orEmpty().distinct().filter { it in known }.take(3)
    return (chosen + known.filter { it !in favorites } + known).distinct().take(3)
}
