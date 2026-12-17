package com.healthdiary.app.data.payments

import androidx.room.withTransaction
import com.healthdiary.app.data.AppDatabase
import com.healthdiary.app.data.SettingsStore
import com.healthdiary.app.data.entity.ExpenseEntryEntity
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs

data class PaymentCaptureResult(val event: PaymentEventEntity, val changedExpense: ExpenseEntryEntity?)
internal fun paymentOwnerKey(identity: String) = paymentHash(identity)

/** Record payments atomically. Legacy refund rows remain untouched for backup compatibility. */
class PaymentLedger(private val db: AppDatabase, private val settings: SettingsStore, private val config: PaymentCaptureStore) {
    suspend fun event(uid: String) = db.paymentEventDao().byUid(uid)

    suspend fun capture(input: PaymentNotificationEvent, now: Long = System.currentTimeMillis()): PaymentCaptureResult? {
        val payment = input.bankSms ?: PaymentNotificationParser.parseReceipt(input.packageName, input.title, input.texts) ?: return null
        val identity = settings.paymentLedgerIdentity.first() ?: return null
        val snapshot = config.state.value
        val at = input.eventTime.takeIf { it > 0 } ?: input.postedAt
        if (!snapshot.enabled || snapshot.owner != paymentOwnerKey(identity) || !snapshot.accepts(payment.source) ||
            (input.fromSuccessPage && !snapshot.alipayPage) || input.postedAt < snapshot.enabledAt ||
            at < snapshot.enabledAt || at > now + 300_000 || now - at > 86_400_000) return null
        suspend fun allowed() = config.state.value.let {
            it.enabled && it.enabledAt == snapshot.enabledAt && it.owner == snapshot.owner && it.accepts(payment.source) &&
                (!input.fromSuccessPage || it.alipayPage)
        } && settings.paymentLedgerIdentity.first() == identity
        return db.withTransaction {
            if (!allowed()) return@withTransaction null
            val key = paymentHash(input.key)
            if (payment.isRefund) {
                val order = payment.orderId ?: return@withTransaction null
                val uid = "auto-pay:" + payment.source.code + ":" + paymentHash(order)
                val original = db.paymentEventDao().byUid(uid) ?: return@withTransaction null
                if (original.kind != "payment" || original.source != payment.source.code ||
                    original.orderId != order || original.expenseUid != uid || original.occurredAt > at ||
                    original.refundedCents != 0L || original.amountCents != payment.cents) return@withTransaction null
                val entry = db.expenseDao().byUid(uid) ?: return@withTransaction null
                if (entry.isIncome != 0 || entry.currency != "CNY" || entry.amount != payment.cents / 100.0) return@withTransaction null
                val refund = PaymentEventEntity("refund:$uid", original.source, "refund", payment.cents,
                    at, key, paymentHash("refund:$uid"), order, original.merchant, uid, "applied")
                db.paymentEventDao().insert(refund)
                db.paymentEventDao().update(original.copy(refundedCents = payment.cents))
                db.syncTombstoneDao().mark(com.healthdiary.app.data.entity.SyncTombstoneEntity("expense", uid, now))
                db.expenseDao().delete(entry)
                check(allowed())
                return@withTransaction PaymentCaptureResult(refund, null)
            }
            // Keep the v313 stable IDs, including the literal payment kind for expenses.
            val kind = if (payment.isIncome) "income" else "payment"
            val stable = payment.orderId ?: if (input.eventTime > 0) "$key|$at|$kind" else "$key|$at|${payment.signature}"
            val uid = "auto-pay:" + payment.source.code + ":" + paymentHash(stable)
            if (db.paymentEventDao().byUid(uid) != null) return@withTransaction null
            val previous = db.paymentEventDao().latest(key, payment.signature)
            if (input.eventTime == 0L && previous != null && at - previous.occurredAt in 0..10_000) return@withTransaction null
            val otherSources = if (payment.source == PaymentSource.BANK_SMS) listOf("wechat", "alipay", "douyin", "shopping", "page")
                else listOf(PaymentSource.BANK_SMS.code)
            val matching = otherSources.flatMap { db.paymentEventDao().payments(it, at - 15_000, at + 15_000) }
                .filter { it.amountCents == payment.cents && it.expenseUid != null }
            if (!payment.isIncome && matching.singleOrNull() != null) return@withTransaction null
            if (!payment.isIncome && payment.source == PaymentSource.ALIPAY && db.paymentEventDao()
                    .payments(payment.source.code, at - 15_000, at + 15_000).any {
                        it.amountCents == payment.cents &&
                            (it.notificationKey in PAGE_KEYS) != input.fromSuccessPage &&
                            (it.merchant == null || payment.merchant == null || it.merchant == payment.merchant)
                    }) return@withTransaction null
            // A tombstone also prevents re-creating a deleted receipt after restore/re-delivery.
            if (db.expenseDao().byUid(uid) != null || db.syncTombstoneDao().contains("expense", uid)) return@withTransaction null
            val event = PaymentEventEntity(uid, payment.source.code, kind, payment.cents, at, key,
                payment.signature, payment.orderId, payment.merchant, uid, "applied")
            val entry = ExpenseEntryEntity(date = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).toLocalDate().toString(),
                amount = payment.cents / 100.0, category = null, note = payment.initialNote,
                createdAt = at, isIncome = if (payment.isIncome) 1 else 0, updatedAt = now, uid = uid, currency = "CNY")
            val changed = entry.copy(id = db.expenseDao().insert(entry))
            db.paymentEventDao().insert(event)
            check(allowed()) { "记账账号或自动记账设置已变化" }
            PaymentCaptureResult(event, changed)
        }
    }

    private suspend fun pageOwner(): String? {
        val identity = settings.paymentLedgerIdentity.first() ?: return null
        val owner = paymentOwnerKey(identity)
        return owner.takeIf { config.state.value.let { it.alipayPage && it.owner == owner } }
    }

    internal suspend fun previewPage(page: PaymentPage, now: Long): PaymentPagePreview? {
        val owner = pageOwner() ?: return null
        return db.withTransaction {
            val candidates = pageCandidates(page, now)
            if (pageOwner() != owner) return@withTransaction null
            val allCats = db.expenseCategoryDao().getByUsage()
            PaymentPagePreview(
                owner = owner,
                page = page,
                triggeredAt = now,
                candidates = candidates,
                categories = allCats.filter { it.isIncome == 0 }.map { it.name },
                incomeCategories = allCats.filter { it.isIncome == 1 }.map { it.name }
            )
        }
    }

    private suspend fun pageCandidates(page: PaymentPage, now: Long): List<PaymentPageMatch> {
        if (page.cents <= 0L) return emptyList()
        val at = page.paidAt ?: now
        val day = paymentDate(at)
        val earliest = if (page.paidAt == null && !page.isSuccessPage) "0000-01-01"
            else day.minusDays(1).toString()
        val amount = page.cents / 100.0
        val incomeFlag = if (page.isIncome) 1 else 0
        return db.expenseDao().paymentCandidates(earliest, day.plusDays(1).toString(), amount - .005, amount + .005, incomeFlag)
            .mapNotNull { entry ->
                val source = PaymentSource.fromUid(entry.uid)
                if (page.source == PaymentSource.ALIPAY.code && source == PaymentSource.WECHAT) return@mapNotNull null
                val event = db.paymentEventDao().byUid(entry.uid)
                val time = if (event == null || event.notificationKey == PAYMENT_DETAIL_KEY) entry.createdAt else event.occurredAt
                val hasTime = page.paidAt != null || page.isSuccessPage
                val names = listOfNotNull(page.description, page.merchant)
                val descriptionMatches = names.any { name ->
                    paymentNamesMatch(name, entry.note) || paymentNamesMatch(name, event?.merchant)
                }
                val near = hasTime && abs(time - at) <= 120_000 && entry.date == paymentDate(time).toString()
                PaymentPageMatch(entry, descriptionMatches, near)
            }.sortedByDescending { it.near }
    }

    internal suspend fun savePage(
        preview: PaymentPagePreview,
        selected: PaymentPageMatch?,
        category: String?,
        note: String,
        date: LocalDate,
        now: Long = System.currentTimeMillis(),
        editedTime: java.time.LocalTime? = null,
        isIncome: Boolean = preview.page.isIncome,
        editedCents: Long? = null
    ): ExpenseEntryEntity = db.withTransaction {
        check(!preview.ambiguous && selected == preview.suggested) { "未能匹配账单，请重新识别" }
        check(pageOwner() == preview.owner) { "记账账号或页面识别设置已变化，请重新识别" }
        val page = preview.page
        val finalCents = editedCents ?: page.cents
        val occurredAt = page.paidAt ?: preview.triggeredAt
        val zone = ZoneId.systemDefault()
        val recordedAt = if (editedTime == null && date == paymentDate(occurredAt)) occurredAt
            else date.atTime(editedTime ?: Instant.ofEpochMilli(occurredAt).atZone(zone).toLocalTime())
                .atZone(zone).toInstant().toEpochMilli()
        val saved = if (selected != null) {
            val previous = db.expenseDao().byUid(selected.entry.uid)
            check(previous == selected.entry) { "原账单已变化，请重新识别" }
            val updatedAmount = if (editedCents != null && editedCents > 0L) editedCents / 100.0 else requireNotNull(previous).amount
            requireNotNull(previous)
            val keepOriginalTime = editedTime == null && page.paidAt == null
            previous.copy(
                amount = updatedAmount, category = category, note = note.takeIf(String::isNotBlank), updatedAt = now,
                date = if (keepOriginalTime) previous.date else date.toString(),
                createdAt = if (keepOriginalTime) previous.createdAt else recordedAt
            )
                .also { db.expenseDao().update(it) }
        } else {
            check(finalCents > 0L) { "请输入大于 0 的金额" }
            if (editedCents == null || editedCents == page.cents) {
                val previousIds = preview.candidates.map { it.entry.uid }.toSet()
                check(pageCandidates(page, preview.triggeredAt).none { it.entry.uid !in previousIds }) {
                    "刚收到一笔可能对应的记录，请重新识别后选择"
                }
            }
            val uid = "auto-pay:${page.source}:page:${java.util.UUID.randomUUID()}"
            val entry = ExpenseEntryEntity(
                date = date.toString(),
                amount = finalCents / 100.0,
                category = category,
                note = note.takeIf(String::isNotBlank),
                createdAt = recordedAt,
                isIncome = if (isIncome) 1 else 0,
                updatedAt = now,
                uid = uid
            )
            val saved = entry.copy(id = db.expenseDao().insert(entry))
            db.paymentEventDao().insert(PaymentEventEntity(uid, page.source, if (isIncome) "income" else "payment", finalCents, recordedAt,
                PAYMENT_DETAIL_KEY, "", null, page.merchant, uid, "applied"))
            saved
        }
        check(pageOwner() == preview.owner) { "记账账号或页面识别设置已变化，请重新识别" }
        saved
    }
}

internal const val ALIPAY_PAGE_INPUT = "alipay-success-page"
private val ALIPAY_PAGE_KEY = paymentHash(ALIPAY_PAGE_INPUT)
private val PAYMENT_DETAIL_KEY = paymentHash("payment-page-confirmed")
private val PAGE_KEYS = setOf(ALIPAY_PAGE_KEY, PAYMENT_DETAIL_KEY)

internal fun paymentDate(time: Long): LocalDate = Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()).toLocalDate()

internal fun paymentNamesMatch(name: String, recorded: String?): Boolean {
    fun normalize(value: String) = java.text.Normalizer.normalize(value, java.text.Normalizer.Form.NFKC)
        .filter(Char::isLetterOrDigit).lowercase(java.util.Locale.ROOT)
    val quantity = Regex("\\s*(?:[*×xX]\\s*\\d+|\\d+\\s*(?:件|支|瓶|盒|包|袋|个))$")
    val generic = setOf("购物", "日用", "日用品", "商品", "商家", "待补充", "其他", "抖音", "拼多多", "淘宝", "京东")
    val cleaned = cleanPaymentProductTitle(name)
    val normalized = normalize(cleaned)
    val ellipsis = Regex("[.…⋯]$")
    val truncated = ellipsis.containsMatchIn(cleaned)
    if (normalized.length < 2) return false
    return recorded.orEmpty().removeSuffix("（待补充）").split(" · ")
        .map { it.replace(Regex("【[^】]+】\\s*$"), "").trim().replace(quantity, "") }
        .any { note ->
            val it = normalize(note)
            val commonPrefix = if (truncated || ellipsis.containsMatchIn(note)) normalized.commonPrefixWith(it).length else 0
            it == normalized || (it.length >= 2 && it !in generic && normalized.contains(it)) ||
            (normalized.length >= 4 && normalized !in generic &&
                (if (truncated) it.startsWith(normalized) else it.contains(normalized))) ||
                (commonPrefix >= 12 && commonPrefix * 4 >= minOf(it.length, normalized.length) * 3)
        }
}

internal data class PaymentPageMatch(val entry: ExpenseEntryEntity, val nameMatches: Boolean, val near: Boolean)

internal data class PaymentPagePreview(
    val owner: String,
    val page: PaymentPage,
    val triggeredAt: Long,
    val candidates: List<PaymentPageMatch>,
    val categories: List<String>,
    val incomeCategories: List<String> = emptyList()
) {
    private val matching = candidates.filter { it.nameMatches }.let { matches ->
        if (matches.size > 1) matches.filter { it.near }.ifEmpty { matches } else matches
    }
    val suggested = matching.singleOrNull()
    val ambiguous = matching.size > 1

    fun categoryFor(match: PaymentPageMatch?, isIncome: Boolean = page.isIncome): String? =
        match?.entry?.category?.takeUnless { it.isBlank() || it == "待补充" }
            ?: suggestedPaymentCategory(page, isIncome)

    fun noteFor(match: PaymentPageMatch?): String {
        if (match == null) return page.note.ifBlank {
            PaymentSource.entries.firstOrNull { it.code == page.source }?.noteTag.orEmpty()
        }
        val existing = match.entry.note.orEmpty()
        val source = PaymentSource.fromUid(match.entry.uid)
        if (source?.isUnfilledNote(existing) == true) return page.note.ifBlank { source.noteTag.orEmpty() }
        if (!existing.endsWith("（待补充）") && listOfNotNull(page.description, page.merchant).any {
                paymentNamesMatch(it, existing)
            }) return page.withPlatform(existing)
        val note = if (existing.endsWith("（待补充）")) {
            page.note.ifBlank { existing.removeSuffix("（待补充）") }
        } else {
            listOf(existing, page.note).filter { it.isNotBlank() }.let { parts ->
                if (parts.size == 2 && parts[0].contains(parts[1])) parts[0] else {
                    val prior = page.platform?.let { parts.firstOrNull()?.removeSuffix("【$it】") }.orEmpty()
                    if (prior.isBlank() || parts.size < 2) parts.joinToString(" · ")
                    else page.withPlatform(if (page.detailNote.isBlank() || prior.contains(page.detailNote)) prior
                        else "$prior · ${page.detailNote}")
                }
            }
        }
        return note
    }
}
