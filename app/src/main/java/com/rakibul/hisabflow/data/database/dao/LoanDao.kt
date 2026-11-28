package com.rakibul.hisabflow.data.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.rakibul.hisabflow.data.database.entity.DebtPayment
import com.rakibul.hisabflow.data.database.entity.Loan
import kotlinx.coroutines.flow.Flow

@Dao
interface LoanDao {
    @Query("SELECT * FROM loans ORDER BY dateEpochMillis DESC")
    fun getAll(): Flow<List<Loan>>

    @Query("SELECT * FROM loans WHERE kind = :kind ORDER BY dateEpochMillis DESC")
    fun getByKind(kind: String): Flow<List<Loan>>

    @Query("SELECT * FROM loans WHERE id = :id")
    fun getById(id: Long): Flow<Loan?>

    @Query("SELECT COALESCE(SUM(amountMinor), 0) FROM debt_payments WHERE loanId = :loanId")
    fun sumPayments(loanId: Long): Flow<Long>

    @Query("SELECT * FROM debt_payments WHERE loanId = :loanId ORDER BY dateEpochMillis DESC")
    fun getPayments(loanId: Long): Flow<List<DebtPayment>>

    @Query("SELECT * FROM loans WHERE personName LIKE '%' || :query || '%' ORDER BY dateEpochMillis DESC")
    fun search(query: String): Flow<List<Loan>>

    @Insert
    suspend fun insertLoan(loan: Loan): Long

    @Update
    suspend fun updateLoan(loan: Loan)

    @Delete
    suspend fun deleteLoan(loan: Loan)

    @Insert
    suspend fun insertPayment(payment: DebtPayment): Long

    @Delete
    suspend fun deletePayment(payment: DebtPayment)
}
