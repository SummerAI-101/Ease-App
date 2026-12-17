package com.healthdiary.app.data.payments

import androidx.room.*
import kotlinx.coroutines.flow.Flow

/** Receipt metadata and refund history. Notification bodies and card numbers are never stored. */
@Entity(tableName = "payment_event")
data class PaymentEventEntity(
    @PrimaryKey val uid: String,
    val source: String,
    val kind: String,
    val amountCents: Long,
    val occurredAt: Long,
    val notificationKey: String,
    val signature: String,
    val orderId: String?,
    val merchant: String?,
    val expenseUid: String?,
    val state: String,
    val refundedCents: Long = 0
)

@Dao
interface PaymentEventDao {
    @Query("SELECT * FROM payment_event WHERE uid = :uid LIMIT 1")
    suspend fun byUid(uid: String): PaymentEventEntity?
    @Query("SELECT * FROM payment_event WHERE notificationKey = :key AND signature = :signature ORDER BY occurredAt DESC LIMIT 1")
    suspend fun latest(key: String, signature: String): PaymentEventEntity?
    @Query("SELECT * FROM payment_event WHERE kind = 'payment' AND source = :source AND occurredAt BETWEEN :from AND :to ORDER BY occurredAt DESC")
    suspend fun payments(source: String, from: Long, to: Long): List<PaymentEventEntity>
    @Query("SELECT * FROM payment_event WHERE kind = 'refund' AND state = 'pending' ORDER BY occurredAt DESC")
    fun pendingRefunds(): Flow<List<PaymentEventEntity>>
    @Query("SELECT * FROM payment_event WHERE kind = 'refund' AND state != 'pending' ORDER BY occurredAt DESC LIMIT 20")
    fun refundHistory(): Flow<List<PaymentEventEntity>>
    @Insert suspend fun insert(event: PaymentEventEntity)
    @Update suspend fun update(event: PaymentEventEntity)
    @Query("DELETE FROM payment_event") suspend fun clearAll()
}
