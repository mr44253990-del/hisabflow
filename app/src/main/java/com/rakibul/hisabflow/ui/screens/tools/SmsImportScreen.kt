package com.rakibul.hisabflow.ui.screens.tools

import android.Manifest
import android.content.pm.PackageManager
import android.provider.Telephony
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.rakibul.hisabflow.data.database.DatabaseProvider
import com.rakibul.hisabflow.data.database.entity.Transaction
import com.rakibul.hisabflow.data.repository.AccountRepository
import com.rakibul.hisabflow.data.repository.TransactionRepository
import com.rakibul.hisabflow.ui.components.AppButton
import com.rakibul.hisabflow.ui.components.AppOutlineButton
import com.rakibul.hisabflow.ui.components.DropdownField
import com.rakibul.hisabflow.ui.components.EmptyState
import com.rakibul.hisabflow.ui.components.GlassCard
import com.rakibul.hisabflow.ui.components.ScreenTopBar
import com.rakibul.hisabflow.ui.components.SectionHeader
import com.rakibul.hisabflow.ui.components.WaveBackground
import com.rakibul.hisabflow.ui.components.formatDate
import com.rakibul.hisabflow.util.SmsParser
import com.rakibul.hisabflow.util.formatMoney
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class SmsPhase { EXPLAIN, LOADING, PREVIEW, EMPTY }

private const val MAX_SMS_SCANNED = 500

/**
 * Optional SMS import tool (v1.3). READ_SMS is asked ONLY here, only when
 * the user taps "Enable SMS import", after a plain-language explanation.
 * The inbox is scanned for bank / mobile-banking senders (bKash, Nagad,
 * Rocket, bank short codes), matching messages are parsed into a preview
 * list, and the user ticks exactly which ones to import — nothing is ever
 * added automatically. Each imported SMS is stored with a stable
 * "SMS-<date>-<amount>" reference so it can never be imported twice.
 * If permission is denied the rest of the app keeps working normally.
 */
@Composable
fun SmsImportScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val db = remember(context) { DatabaseProvider.get(context.applicationContext) }
    val transactionRepository = remember(db) { TransactionRepository(db.transactionDao()) }
    val accountRepository = remember(db) { AccountRepository(db.accountDao(), db.transactionDao()) }
    val accounts by accountRepository.getActive().collectAsState(initial = emptyList())

    var phase by remember { mutableStateOf(SmsPhase.EXPLAIN) }
    var permissionDenied by remember { mutableStateOf(false) }
    var found by remember { mutableStateOf<List<SmsParser.ParsedSms>>(emptyList()) }
    val selected = remember { mutableStateListOf<String>() }
    var selectedAccountId by remember { mutableStateOf<Long?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var importing by remember { mutableStateOf(false) }

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context, Manifest.permission.READ_SMS
        ) == PackageManager.PERMISSION_GRANTED

    fun scanInbox() {
        phase = SmsPhase.LOADING
        scope.launch {
            val parsed = withContext(Dispatchers.IO) {
                val results = mutableListOf<SmsParser.ParsedSms>()
                runCatching {
                    val uri = Telephony.Sms.Inbox.CONTENT_URI
                    val projection = arrayOf(
                        Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE
                    )
                    context.contentResolver.query(
                        uri, projection, null, null, "${Telephony.Sms.DATE} DESC"
                    )?.use { cursor ->
                        val addressIdx = cursor.getColumnIndex(Telephony.Sms.ADDRESS)
                        val bodyIdx = cursor.getColumnIndex(Telephony.Sms.BODY)
                        val dateIdx = cursor.getColumnIndex(Telephony.Sms.DATE)
                        var scanned = 0
                        while (cursor.moveToNext() && scanned < MAX_SMS_SCANNED) {
                            scanned++
                            val sender = if (addressIdx >= 0) cursor.getString(addressIdx).orEmpty() else ""
                            val body = if (bodyIdx >= 0) cursor.getString(bodyIdx).orEmpty() else ""
                            val date = if (dateIdx >= 0) cursor.getLong(dateIdx) else System.currentTimeMillis()
                            if (!SmsParser.isBankSender(sender)) continue
                            SmsParser.parseSms(body, sender, date)?.let { results.add(it) }
                        }
                    }
                }
                results
            }
            found = parsed
            selected.clear()
            selected.addAll(parsed.map { it.reference })
            phase = if (parsed.isEmpty()) SmsPhase.EMPTY else SmsPhase.PREVIEW
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionDenied = false
            scanInbox()
        } else {
            permissionDenied = true
            phase = SmsPhase.EXPLAIN
        }
    }

    fun requestImport() {
        if (hasPermission()) {
            scanInbox()
        } else {
            permissionLauncher.launch(Manifest.permission.READ_SMS)
        }
    }

    fun importSelected() {
        val account = accounts.firstOrNull { it.id == selectedAccountId }
            ?: accounts.firstOrNull()
        if (account == null) {
            message = "Add an account first — imported SMS need an account to go into."
            return
        }
        importing = true
        scope.launch {
            var imported = 0
            var skipped = 0
            withContext(Dispatchers.IO) {
                for (sms in found.filter { it.reference in selected }) {
                    if (transactionRepository.getByReferenceOnce(sms.reference) != null) {
                        skipped++
                        continue
                    }
                    transactionRepository.add(
                        Transaction(
                            type = sms.type,
                            amountMinor = sms.amountMinor,
                            title = sms.merchant,
                            accountId = account.id,
                            dateEpochMillis = sms.dateEpochMillis,
                            description = "Imported from SMS (${sms.sender})",
                            merchant = sms.merchant,
                            reference = sms.reference
                        )
                    )
                    imported++
                }
            }
            importing = false
            message = if (skipped > 0) {
                "Imported $imported transaction(s). $skipped already imported earlier."
            } else {
                "Imported $imported transaction(s) into ${account.name}."
            }
            if (imported > 0) {
                found = found.filter { it.reference !in selected }
                selected.clear()
                if (found.isEmpty()) phase = SmsPhase.EMPTY
            }
        }
    }

    WaveBackground {
        Column(Modifier.fillMaxSize()) {
            ScreenTopBar("Import from SMS", onBack)
            LazyColumn(
                Modifier.fillMaxSize().padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Text(
                            "How this works",
                            fontSize = 16.sp, fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "HisabFlow can read your bank and mobile-banking SMS " +
                                "(bKash, Nagad, Rocket and bank messages) and turn them " +
                                "into transactions — but only the ones you choose. " +
                                "Nothing is added automatically, and your messages never " +
                                "leave this phone.",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Permission is asked only when you tap the button below. " +
                                "If you say no, this tool simply stays off and the rest " +
                                "of HisabFlow works as before.",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
                        )
                    }
                }

                if (permissionDenied) {
                    item {
                        GlassCard(Modifier.fillMaxWidth()) {
                            Text(
                                "SMS permission was denied",
                                fontSize = 15.sp, fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "HisabFlow cannot read bank SMS without the SMS " +
                                    "permission. You can tap below to try again, or " +
                                    "turn it on in your phone's app settings.",
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
                            )
                            Spacer(Modifier.height(12.dp))
                            AppOutlineButton(
                                text = "Try again",
                                onClick = { requestImport() }
                            )
                        }
                    }
                }

                if (phase == SmsPhase.EXPLAIN) {
                    item {
                        AppButton(
                            text = if (hasPermission()) "Scan inbox for bank SMS"
                            else "Enable SMS import",
                            onClick = { requestImport() }
                        )
                    }
                }

                if (phase == SmsPhase.LOADING) {
                    item {
                        GlassCard(Modifier.fillMaxWidth()) {
                            Text("Scanning your inbox for bank SMS…", fontSize = 14.sp)
                        }
                    }
                }

                if (phase == SmsPhase.EMPTY) {
                    item {
                        EmptyState(
                            "No bank SMS found",
                            "No bKash, Nagad, Rocket or bank messages with an amount " +
                                "were found in your inbox. When a bank SMS arrives, " +
                                "come back and scan again."
                        )
                    }
                    item {
                        AppOutlineButton(
                            text = "Scan again",
                            onClick = { requestImport() }
                        )
                    }
                }

                if (phase == SmsPhase.PREVIEW) {
                    item { SectionHeader("Found ${found.size} bank SMS — tick to import") }
                    item {
                        GlassCard(Modifier.fillMaxWidth()) {
                            DropdownField(
                                label = "Import into account",
                                options = accounts,
                                selected = accounts.firstOrNull { it.id == selectedAccountId }
                                    ?: accounts.firstOrNull(),
                                onSelected = { selectedAccountId = it.id },
                                labelOf = { it.name },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    items(found, key = { it.reference }) { sms ->
                        GlassCard(
                            Modifier.fillMaxWidth().clickable {
                                if (sms.reference in selected) selected.remove(sms.reference)
                                else selected.add(sms.reference)
                            }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = sms.reference in selected,
                                    onCheckedChange = { checked ->
                                        if (checked) selected.add(sms.reference)
                                        else selected.remove(sms.reference)
                                    }
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        sms.merchant,
                                        fontSize = 15.sp, fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        "${if (sms.type == "INCOME") "Money in" else "Money out"} " +
                                            "• ${formatDate(sms.dateEpochMillis)} • ${sms.sender}",
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                    )
                                    Text(
                                        sms.rawBody,
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
                                    )
                                }
                                Text(
                                    formatMoney(sms.amountMinor),
                                    fontSize = 15.sp, fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                    item {
                        AppButton(
                            text = if (importing) "Importing…"
                            else "Import selected (${selected.size})",
                            onClick = { if (!importing && selected.isNotEmpty()) importSelected() }
                        )
                    }
                }

                if (message != null) {
                    item {
                        GlassCard(Modifier.fillMaxWidth()) {
                            Text(message ?: "", fontSize = 14.sp)
                        }
                    }
                }
                item { Spacer(Modifier.height(80.dp)) }
            }
        }
    }
}
