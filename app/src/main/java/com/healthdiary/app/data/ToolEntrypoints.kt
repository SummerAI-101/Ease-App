package com.healthdiary.app.data

/** Append once  A later explicit selection is stored unchanged */
internal fun appendToolEntrypoints(existing: List<String>, additions: List<String>): List<String> = (existing + additions).distinct()
