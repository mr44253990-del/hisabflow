package com.rakibul.hisabflow.data.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.rakibul.hisabflow.data.database.entity.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions WHERE deletedAt IS NULL ORDER BY dateEpochMillis DESC, id DESC")
    fun getAll(): Flow<List<Transaction>>

    @Query("SELECT * FROM transactions WHERE id = :id")
    fun getById(id: Long): Flow<Transaction?>

    @Query("SELECT * FROM transactions WHERE deletedAt IS NULL AND dateEpochMillis BETWEEN :start AND :end ORDER BY dateEpochMillis DESC, id DESC")
    fun getByDateRange(start: Long, end: Long): Flow<List<Transaction>>

    @Query("SELECT * FROM transactions WHERE deletedAt IS NULL AND accountId = :accountId ORDER BY dateEpochMillis DESC, id DESC")
    fun getByAccount(accountId: Long): Flow<List<Transaction>>

    @Query("SELECT * FROM transactions WHERE deletedAt IS NULL AND categoryId = :categoryId ORDER BY dateEpochMillis DESC, id DESC")
    fun getByCategory(categoryId: Long): Flow<List<Transaction>>

    @Query("SELECT * FROM transactions WHERE deletedAt IS NULL AND type = :type ORDER BY dateEpochMillis DESC, id DESC")
    fun getByType(type: String): Flow<List<Transaction>>

    @Query("SELECT * FROM transactions WHERE deletedAt IS NULL AND dateEpochMillis BETWEEN :start AND :end AND type = :type ORDER BY dateEpochMillis DESC, id DESC")
    fun getByTypeAndRange(type: String, start: Long, end: Long): Flow<List<Transaction>>

    @Query("SELECT COALESCE(SUM(amountMinor), 0) FROM transactions WHERE deletedAt IS NULL AND type = :type AND dateEpochMillis BETWEEN :start AND :end")
    fun sumByTypeAndRange(type: String, start: Long, end: Long): Flow<Long>

    @Query("SELECT COALESCE(SUM(amountMinor), 0) FROM transactions WHERE deletedAt IS NULL AND type = :type AND categoryId = :categoryId AND dateEpochMillis BETWEEN :start AND :end")
    fun sumByCategoryAndRange(categoryId: Long, type: String, start: Long, end: Long): Flow<Long>

    /** Finds the single TRANSFER leg that records one goal contribution. */
    @Query("SELECT * FROM transactions WHERE reference = :reference LIMIT 1")
    suspend fun getByReferenceOnce(reference: String): Transaction?

    @Query("SELECT COALESCE(SUM(amountMinor), 0) FROM transactions WHERE deletedAt IS NULL AND type = :type AND accountId = :accountId")
    fun sumByTypeAndAccount(type: String, accountId: Long): Flow<Long>

    /**
     * Money transferred INTO this account: the in-leg of a transfer has
     * accountId = destination and toAccountId = NULL (see
     * TransactionRepository.transfer). The out-leg (toAccountId set) is
     * NOT an incoming transfer for its destination — counting it here
     * used to cancel the out-leg out and make every transfer a no-op.
     */
    @Query("SELECT COALESCE(SUM(amountMinor), 0) FROM transactions WHERE deletedAt IS NULL AND type = 'TRANSFER' AND accountId = :accountId AND toAccountId IS NULL")
    fun sumTransfersIn(accountId: Long): Flow<Long>

    /** Money transferred OUT of this account: the out-leg only. */
    @Query("SELECT COALESCE(SUM(amountMinor), 0) FROM transactions WHERE deletedAt IS NULL AND type = 'TRANSFER' AND accountId = :accountId AND toAccountId IS NOT NULL")
    fun sumTransfersOut(accountId: Long): Flow<Long>

    @Query("SELECT * FROM transactions WHERE deletedAt IS NULL AND (title LIKE '%' || :query || '%' OR description LIKE '%' || :query || '%' OR merchant LIKE '%' || :query || '%') ORDER BY dateEpochMillis DESC, id DESC")
    fun search(query: String): Flow<List<Transaction>>

    @Query("SELECT * FROM transactions WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC")
    fun getDeleted(): Flow<List<Transaction>>

    @Insert
    suspend fun insert(transaction: Transaction): Long

    @Insert
    suspend fun insertAll(transactions: List<Transaction>)

    @Update
    suspend fun update(transaction: Transaction)

    @Delete
    suspend fun delete(transaction: Transaction)

    /** Soft delete: moves the transaction to Recently Deleted. */
    @Query("UPDATE transactions SET deletedAt = :deletedAt WHERE id = :id")
    suspend fun softDelete(id: Long, deletedAt: Long)

    /** Restore a soft-deleted transaction. */
    @Query("UPDATE transactions SET deletedAt = NULL WHERE id = :id")
    suspend fun restore(id: Long)

    /** Permanently remove all soft-deleted transactions. */
    @Query("DELETE FROM transactions WHERE deletedAt IS NOT NULL")
    suspend fun purgeDeleted()

    @Query("DELETE FROM transactions WHERE id = :id AND deletedAt IS NOT NULL")
    suspend fun purgeOne(id: Long)
}
