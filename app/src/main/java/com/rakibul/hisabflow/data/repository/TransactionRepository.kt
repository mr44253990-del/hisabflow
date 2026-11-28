package com.rakibul.hisabflow.data.repository

import androidx.room.Transaction as RoomTransaction
import com.rakibul.hisabflow.data.database.dao.TransactionDao
import com.rakibul.hisabflow.data.database.entity.Transaction
import com.rakibul.hisabflow.domain.FinanceCalculator
import kotlinx.coroutines.flow.Flow

class TransactionRepository(private val dao: TransactionDao) {

    fun getAll(): Flow<List<Transaction>> = dao.getAll()
    fun getById(id: Long): Flow<Transaction?> = dao.getById(id)
    fun getByDateRange(start: Long, end: Long): Flow<List<Transaction>> = dao.getByDateRange(start, end)
    fun getByAccount(accountId: Long): Flow<List<Transaction>> = dao.getByAccount(accountId)
    fun getByCategory(categoryId: Long): Flow<List<Transaction>> = dao.getByCategory(categoryId)
    fun getByType(type: String): Flow<List<Transaction>> = dao.getByType(type)
    fun sumByTypeAndRange(type: String, start: Long, end: Long): Flow<Long> = dao.sumByTypeAndRange(type, start, end)
    fun sumByCategoryAndRange(categoryId: Long, type: String, start: Long, end: Long): Flow<Long> =
        dao.sumByCategoryAndRange(categoryId, type, start, end)
    suspend fun getByReferenceOnce(reference: String): Transaction? = dao.getByReferenceOnce(reference)
    suspend fun deleteTransaction(transaction: Transaction) = dao.delete(transaction)
    fun search(query: String): Flow<List<Transaction>> = dao.search(query)
    fun getDeleted(): Flow<List<Transaction>> = dao.getDeleted()

    suspend fun add(transaction: Transaction): Long {
        require(FinanceCalculator.isValidAmount(transaction.amountMinor)) { "Amount must be positive" }
        return dao.insert(transaction)
    }

    suspend fun update(transaction: Transaction) = dao.update(transaction)

    suspend fun softDelete(id: Long) = dao.softDelete(id, System.currentTimeMillis())
    suspend fun restore(id: Long) = dao.restore(id)
    suspend fun purgeDeleted() = dao.purgeDeleted()
    suspend fun purgeOne(id: Long) = dao.purgeOne(id)

    /**
     * Atomic transfer: inserts two TRANSFER legs (one out of the source
     * account, one into the destination) in a single DB transaction, so
     * the books can never end up half-updated.
     *
     * The legs are told apart by toAccountId: the out-leg carries the
     * destination (toAccountId = destination), the in-leg carries NULL —
     * its accountId IS the destination. This is what the balance sums
     * (sumTransfersIn/Out) rely on; giving the in-leg a toAccountId made
     * every transfer net to zero on both accounts.
     */
    @RoomTransaction
    suspend fun transfer(
        amountMinor: Long,
        fromAccountId: Long,
        toAccountId: Long,
        title: String,
        dateEpochMillis: Long,
        description: String = ""
    ) {
        require(FinanceCalculator.isValidAmount(amountMinor)) { "Amount must be positive" }
        require(fromAccountId != toAccountId) { "Source and destination must differ" }
        val outLeg = Transaction(
            type = "TRANSFER", amountMinor = amountMinor, title = title,
            accountId = fromAccountId, toAccountId = toAccountId,
            dateEpochMillis = dateEpochMillis, description = description
        )
        val inLeg = outLeg.copy(id = 0L, accountId = toAccountId, toAccountId = null)
        dao.insert(outLeg)
        dao.insert(inLeg)
    }
}
