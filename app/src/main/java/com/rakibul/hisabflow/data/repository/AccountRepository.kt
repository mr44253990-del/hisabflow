package com.rakibul.hisabflow.data.repository

import com.rakibul.hisabflow.data.database.dao.AccountDao
import com.rakibul.hisabflow.data.database.dao.TransactionDao
import com.rakibul.hisabflow.data.database.entity.Account
import com.rakibul.hisabflow.domain.FinanceCalculator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class AccountRepository(
    private val accountDao: AccountDao,
    private val transactionDao: TransactionDao
) {
    fun getAll(): Flow<List<Account>> = accountDao.getAll()
    fun getActive(): Flow<List<Account>> = accountDao.getActive()
    fun getById(id: Long): Flow<Account?> = accountDao.getById(id)

    suspend fun getByIdOnce(id: Long): Account? = accountDao.getByIdOnce(id)

    suspend fun add(account: Account): Long = accountDao.insert(account)
    suspend fun update(account: Account) = accountDao.update(account)
    suspend fun delete(account: Account) = accountDao.delete(account)

    /** Live balance of one account, computed through FinanceCalculator. */
    fun balanceOf(account: Account): Flow<Long> = combine(
        transactionDao.sumByTypeAndAccount("INCOME", account.id),
        transactionDao.sumByTypeAndAccount("EXPENSE", account.id),
        transactionDao.sumTransfersIn(account.id),
        transactionDao.sumTransfersOut(account.id)
    ) { income, expense, inT, outT ->
        FinanceCalculator.accountBalance(account.openingBalanceMinor, income, expense, inT, outT)
    }
}
