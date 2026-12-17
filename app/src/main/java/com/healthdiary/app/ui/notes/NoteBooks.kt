package com.healthdiary.app.ui.notes

import com.healthdiary.app.data.entity.NoteEntity
import java.time.LocalDate
import java.time.YearMonth

/** 每月一号发当月本子，无篇数门槛；旧本子永远保留，年册实时汇集全年笔记。 */
object NoteBooks {
    fun hasContent(note: NoteEntity) = note.content.isNotBlank() || note.photosJson != "[]" && NotePhotos.hasPhotos(note.photosJson)
    fun isCountable(content: String) = content.isNotBlank()
    fun monthKeyOf(date: String) = date.take(7)
    fun nextMonthKey(monthKey: String) = YearMonth.parse(monthKey).plusMonths(1).toString()
    fun prevMonthKey(monthKey: String) = YearMonth.parse(monthKey).minusMonths(1).toString()
    fun issueDateOf(monthKey: String) = "$monthKey-01"
    fun isMonthOver(monthKey: String, today: String) = monthKey < monthKeyOf(today)
    private fun validMonth(value: String) = runCatching { YearMonth.parse(value) }.isSuccess

    fun countByMonth(notes: List<NoteEntity>): Map<String, Int> = notes
        .filter { hasContent(it) && validMonth(monthKeyOf(it.date)) }
        .groupingBy { monthKeyOf(it.date) }.eachCount()

    fun eligibleMonths(counts: Map<String, Int>, today: String): Set<String> =
        counts.keys.filter { validMonth(it) && it <= monthKeyOf(today) }.toSet() + monthKeyOf(today)

    fun mergeEarned(stored: Set<String>, counts: Map<String, Int>, today: String): Set<String> =
        stored.filter(::validMonth).toSet() + eligibleMonths(counts, today)

    fun shelfMonths(today: String, earned: Set<String>, minMonths: Int = 12): List<String> {
        val current = YearMonth.from(LocalDate.parse(today))
        val oldest = minOf(current.minusMonths((minMonths.coerceAtLeast(1) - 1).toLong()),
            earned.filter(::validMonth).minOrNull()?.let(YearMonth::parse) ?: current)
        return generateSequence(current) { it.minusMonths(1) }.takeWhile { it >= oldest }.map { it.toString() }.toList()
    }

    fun yearKey(year: Int) = "$year-year"
    fun isYear(key: String) = key.endsWith("-year")
    fun contains(key: String, date: String) =
        if (isYear(key)) date.take(4) == key.take(4) else monthKeyOf(date) == key

    fun notesOf(key: String, notes: List<NoteEntity>): List<NoteEntity> = notes
        .filter { contains(key, it.date) && hasContent(it) }
        .sortedWith(compareBy({ it.date }, { it.createdAt }, { it.id }))

    fun shelfYears(today: String, months: Collection<String>): List<Int> {
        val year = LocalDate.parse(today).year
        val oldest = months.filter(::validMonth).minOfOrNull { YearMonth.parse(it).year } ?: year
        return (minOf(year, oldest)..year).reversed().toList()
    }

    fun encodeCsv(keys: Collection<String>) = keys.filter(::validMonth).sorted().joinToString(",")
    fun decodeCsv(raw: String) = raw.split(',').map(String::trim).filter(::validMonth).toSet()
}

