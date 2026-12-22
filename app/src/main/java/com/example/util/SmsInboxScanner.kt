package com.example.util

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Telephony
import androidx.core.content.ContextCompat
import com.example.data.model.TransactionEntity
import com.example.data.repository.AccountingRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext

object SmsInboxScanner {

    /**
     * Scans recent SMS from device's SMS Inbox and parses any banking transactions.
     * Inserts newly discovered banking messages into the database under STATUS_PENDING.
     * Returns the count of newly imported transactions.
     */
    suspend fun scanRecentSms(context: Context, repository: AccountingRepository): Int = withContext(Dispatchers.IO) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) != PackageManager.PERMISSION_GRANTED) {
            return@withContext 0
        }

        var newTransactionsCount = 0
        val contentResolver = context.contentResolver

        val uri = Telephony.Sms.Inbox.CONTENT_URI
        val projection = arrayOf(
            Telephony.Sms._ID,
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE
        )

        // Read last 150 messages
        val sortOrder = "${Telephony.Sms.DATE} DESC LIMIT 150"

        val bankAccounts = repository.allBankAccounts.firstOrNull() ?: emptyList()

        try {
            contentResolver.query(uri, projection, null, null, sortOrder)?.use { cursor ->
                val bodyIndex = cursor.getColumnIndex(Telephony.Sms.BODY)
                val addressIndex = cursor.getColumnIndex(Telephony.Sms.ADDRESS)
                val dateIndex = cursor.getColumnIndex(Telephony.Sms.DATE)

                while (cursor.moveToNext()) {
                    val body = cursor.getString(bodyIndex) ?: continue
                    val address = cursor.getString(addressIndex) ?: ""
                    val date = cursor.getLong(dateIndex)

                    val parsed = SmsParser.parse(body, address) ?: continue

                    // Check if already in DB
                    val count = repository.countByRawSms(body)
                    if (count > 0) continue

                    val similar = repository.findSimilarTransaction(parsed.amount, parsed.isIncoming, date)
                    if (similar != null) continue

                    // Match with user registered banks
                    val matchedBank = bankAccounts.find { bank ->
                        val bNameLower = bank.name.lowercase().trim()
                        val accNum = bank.accountNumber.trim()
                        (bNameLower.isNotBlank() && (parsed.bankName.lowercase().contains(bNameLower) || bNameLower.contains(parsed.bankName.lowercase()) || body.contains(bank.name, ignoreCase = true))) ||
                        (accNum.length >= 4 && body.contains(accNum))
                    }

                    val entity = TransactionEntity(
                        amount = parsed.amount,
                        isIncoming = parsed.isIncoming,
                        type = TransactionEntity.TYPE_SHOP, // Default rule 1: incoming money is considered Shop's Money
                        status = TransactionEntity.STATUS_PENDING, // 0 = Pending/Unseen
                        isCleared = false,
                        bankId = matchedBank?.id,
                        notes = "دریافت خودکار از ${matchedBank?.name ?: parsed.bankName}",
                        date = if (date > 0) date else parsed.date,
                        rawSms = body,
                        bankName = matchedBank?.name ?: parsed.bankName
                    )

                    repository.insertTransaction(entity)
                    newTransactionsCount++
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        if (newTransactionsCount > 0) {
            NotificationHelper.showPendingSmsNotification(context, newTransactionsCount)
        }

        return@withContext newTransactionsCount
    }
}
