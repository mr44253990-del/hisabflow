package com.rakibul.hisabflow.data.repository

import com.rakibul.hisabflow.data.database.dao.LoanDao
import com.rakibul.hisabflow.data.database.entity.DebtPayment
import com.rakibul.hisabflow.data.database.entity.Loan
import kotlinx.coroutines.flow.Flow

class LoanRepository(private val dao: LoanDao) {
    fun getAll(): Flow<List<Loan>> = dao.getAll()
    fun getByKind(kind: String): Flow<List<Loan>> = dao.getByKind(kind)
    fun getById(id: Long): Flow<Loan?> = dao.getById(id)
    fun sumPayments(loanId: Long): Flow<Long> = dao.sumPayments(loanId)
    fun getPayments(loanId: Long): Flow<List<DebtPayment>> = dao.getPayments(loanId)
    fun search(query: String): Flow<List<Loan>> = dao.search(query)

    suspend fun addLoan(loan: Loan): Long = dao.insertLoan(loan)
    suspend fun updateLoan(loan: Loan) = dao.updateLoan(loan)
    suspend fun deleteLoan(loan: Loan) = dao.deleteLoan(loan)
    suspend fun addPayment(payment: DebtPayment): Long = dao.insertPayment(payment)
    suspend fun deletePayment(payment: DebtPayment) = dao.deletePayment(payment)
}
