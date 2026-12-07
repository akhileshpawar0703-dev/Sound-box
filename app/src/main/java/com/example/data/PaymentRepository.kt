package com.example.data

import kotlinx.coroutines.flow.Flow

class PaymentRepository(private val paymentDao: PaymentDao) {
  val payments: Flow<List<PaymentEntity>> = paymentDao.observeRecentPayments()

  val allTotal: Flow<Double> = paymentDao.observeAllTotal()
  val allCount: Flow<Int> = paymentDao.observeAllCount()
  val liveTotal: Flow<Double> = paymentDao.observeLiveTotal()
  val liveCount: Flow<Int> = paymentDao.observeLiveCount()

  fun paymentsSince(sinceMillis: Long): Flow<List<PaymentEntity>> =
    paymentDao.observePaymentsSince(sinceMillis)

  /** Every payment from [fromMillis] up to, but not including, [toMillis]; used for exports. */
  suspend fun paymentsBetween(fromMillis: Long, toMillis: Long): List<PaymentEntity> =
    paymentDao.getBetween(fromMillis, toMillis)

  /** The newest payment, for replaying it; demo payments only count when [includeDemo] is true. */
  suspend fun latestPayment(includeDemo: Boolean): PaymentEntity? = paymentDao.getLatest(includeDemo)

  /** True when a real payment of this amount was already saved around [fromMillis]..[toMillis]. */
  suspend fun hasLivePaymentNear(amount: Double, fromMillis: Long, toMillis: Long): Boolean =
    paymentDao.countLiveNear(amount, fromMillis, toMillis) > 0

  suspend fun recordPayment(payment: PaymentEntity): Long = paymentDao.insertPayment(payment)

  suspend fun deletePayment(id: Long) = paymentDao.deleteById(id)

  suspend fun clearAllPayments() = paymentDao.clearAll()

  /** Removes only the sample and demo payments; real payments are kept. */
  suspend fun clearSimulatedPayments() = paymentDao.deleteSimulated()
}
