package com.example.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.example.data.db.AppDatabase
import com.example.data.model.TransactionEntity
import com.example.util.NotificationHelper
import com.example.util.SmsParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Telephony.Sms.Intents.SMS_RECEIVED_ACTION) {
            val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
            if (messages.isNullOrEmpty()) return

            val fullBody = StringBuilder()
            var sender = ""
            for (sms in messages) {
                fullBody.append(sms.displayMessageBody)
                if (sender.isEmpty()) {
                    sender = sms.displayOriginatingAddress ?: ""
                }
            }

            val bodyStr = fullBody.toString()
            val parsed = SmsParser.parse(bodyStr, sender)
            if (parsed != null) {
                val pendingResult = goAsync()
                val db = AppDatabase.getDatabase(context)
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        // Check if already inserted
                        val existingCount = db.transactionDao().countByRawSms(bodyStr)
                        if (existingCount > 0) return@launch

                        val similar = db.transactionDao().findSimilar(parsed.amount, parsed.isIncoming, parsed.date)
                        if (similar != null) return@launch

                        // Try to match parsed bankName or sender or text with user's defined bank accounts
                        val allBanks = db.bankAccountDao().getAllBankAccounts().firstOrNull() ?: emptyList()
                        val matchedBank = allBanks.find { bank ->
                            val bNameLower = bank.name.lowercase().trim()
                            val accNum = bank.accountNumber.trim()
                            (bNameLower.isNotBlank() && (parsed.bankName.lowercase().contains(bNameLower) || bNameLower.contains(parsed.bankName.lowercase()) || bodyStr.contains(bank.name, ignoreCase = true))) ||
                            (accNum.length >= 4 && bodyStr.contains(accNum))
                        }

                        val entity = TransactionEntity(
                            amount = parsed.amount,
                            isIncoming = parsed.isIncoming,
                            type = TransactionEntity.TYPE_SHOP, // Default rule 1: incoming money is considered Shop's Money
                            status = TransactionEntity.STATUS_PENDING, // 0 = Pending/Unseen
                            isCleared = false,
                            bankId = matchedBank?.id,
                            notes = "دریافت خودکار از ${matchedBank?.name ?: parsed.bankName}",
                            date = parsed.date,
                            rawSms = bodyStr,
                            bankName = matchedBank?.name ?: parsed.bankName
                        )
                        db.transactionDao().insert(entity)

                        NotificationHelper.showPendingSmsNotification(context, 1)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }
}
