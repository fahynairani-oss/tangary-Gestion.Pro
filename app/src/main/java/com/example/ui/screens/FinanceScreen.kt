package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.currency.AriaryFormatter
import com.example.core.date.TangaryDateUtil
import com.example.data.local.entity.*
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.TangaryUiState

@Composable
fun FinanceScreen(
    state: TangaryUiState,
    onSelectFinanceOrg: (Long) -> Unit,
    onCreateOrganization: (String, String, String, Long) -> Unit,
    onCreateAccount: (Long, String, String, Long, String, String) -> Unit,
    onRecordTransaction: (TransactionEntity) -> Unit,
    onDeleteTransaction: (Long) -> Unit,
    onExecuteTransfer: (Long, Long, Long, Long, String, String, Boolean) -> Unit,
    onSaveDebt: (DebtEntity) -> Unit,
    onPayDebt: (Long, Long, Long?, Long) -> Unit,
    onDeleteDebt: (Long) -> Unit,
    onSaveReceivable: (ReceivableEntity) -> Unit,
    onCollectReceivable: (Long, Long, Long?, Long) -> Unit,
    onDeleteReceivable: (Long) -> Unit,
    onConsumeDrillDown: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val activeOrgId = state.activeFinanceOrgId ?: state.organizations.firstOrNull()?.id ?: 1L
    val activeOrg = state.organizations.firstOrNull { it.id == activeOrgId }

    var activeTab by remember { mutableIntStateOf(0) } // 0: Opérations, 1: Comptes, 2: Transferts, 3: Dettes & Créances, 4: Bilan Global
    var txTypeFilter by remember { mutableStateOf<String?>(null) }
    var showAddOrgDialog by remember { mutableStateOf(false) }

    LaunchedEffect(state.pendingFinanceTab, state.pendingFinanceTxFilter) {
        val tab = state.pendingFinanceTab
        if (tab != null) {
            activeTab = tab.coerceIn(0, 4)
            txTypeFilter = state.pendingFinanceTxFilter
            onConsumeDrillDown()
        }
    }
    var showAddAccountDialog by remember { mutableStateOf(false) }
    var showTxDialog by remember { mutableStateOf(false) }
    var txInitialType by remember { mutableStateOf("RECETTE") }
    var showTransferDialog by remember { mutableStateOf(false) }
    var showDebtDialog by remember { mutableStateOf(false) }
    var showReceivableDialog by remember { mutableStateOf(false) }
    var txToDelete by remember { mutableStateOf<TransactionEntity?>(null) }

    val orgAccounts = remember(state.accounts, activeOrgId) {
        state.accounts.filter { it.organizationId == activeOrgId }
    }
    val orgTransactions = remember(state.transactions, activeOrgId) {
        state.transactions.filter { it.organizationId == activeOrgId }
    }
    val orgTransfers = remember(state.transfers, activeOrgId) {
        state.transfers.filter { it.sourceOrganizationId == activeOrgId || it.destinationOrganizationId == activeOrgId }
    }
    val orgDebts = remember(state.debts, activeOrgId) {
        state.debts.filter { it.organizationId == activeOrgId }
    }
    val orgReceivables = remember(state.receivables, activeOrgId) {
        state.receivables.filter { it.organizationId == activeOrgId }
    }

    val totalOrgBalance = orgAccounts.sumOf { it.currentBalanceAr }
    val totalOrgRecettes = orgTransactions.filter { it.type == "RECETTE" }.sumOf { it.amountAr }
    val totalOrgDepenses = orgTransactions.filter { it.type == "DEPENSE" }.sumOf { it.amountAr }

    Scaffold(
        floatingActionButton = {
            if (activeTab != 4) {
                FloatingActionButton(
                    onClick = {
                        when (activeTab) {
                            1 -> showAddAccountDialog = true
                            2 -> showTransferDialog = true
                            3 -> showDebtDialog = true
                            else -> {
                                txInitialType = "RECETTE"
                                showTxDialog = true
                            }
                        }
                    },
                    containerColor = Emerald600,
                    contentColor = PureWhite,
                    modifier = Modifier.testTag("finance_primary_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Ajouter une opération financière")
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Sélecteur strict d'organisation + bouton ajout illimité
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Gestion Financière Isolée", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            text = "Espace actif : ${activeOrg?.name ?: "—"} (Comptabilité séparée)",
                            style = MaterialTheme.typography.bodySmall,
                            color = Emerald600
                        )
                    }
                    FilledTonalButton(
                        onClick = { showAddOrgDialog = true },
                        modifier = Modifier.testTag("add_org_button")
                    ) {
                        Icon(Icons.Default.AddBusiness, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Espace")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OrganizationChipRow(
                    organizations = state.organizations,
                    selectedOrgId = activeOrgId,
                    includeGlobalOption = false,
                    onSelectOrg = { id -> if (id != null) onSelectFinanceOrg(id) }
                )
            }

            // Solde et KPI strictement pour l'organisation active
            if (activeTab != 4) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MidnightBlue800,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "SOLDE TOTAL • ${activeOrg?.name ?: ""}",
                                style = MaterialTheme.typography.labelMedium,
                                color = Gold400
                            )
                            Text(
                                text = AriaryFormatter.format(totalOrgBalance),
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = PureWhite,
                                modifier = Modifier.testTag("active_org_balance_text")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Recettes : ${AriaryFormatter.format(totalOrgRecettes)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Emerald100
                                )
                                Text(
                                    text = "Dépenses : ${AriaryFormatter.format(totalOrgDepenses)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFFFCA5A5)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { txInitialType = "RECETTE"; showTxDialog = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = Emerald600),
                                    modifier = Modifier.weight(1f).testTag("new_recette_btn")
                                ) {
                                    Text("+ Recette")
                                }
                                Button(
                                    onClick = { txInitialType = "DEPENSE"; showTxDialog = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = Gold600),
                                    modifier = Modifier.weight(1f).testTag("new_depense_btn")
                                ) {
                                    Text("- Dépense")
                                }
                            }
                        }
                    }
                }
            }

            // Onglets Financiers
            item {
                ScrollableTabRow(selectedTabIndex = activeTab, edgePadding = 0.dp) {
                    listOf("Opérations", "Comptes (${orgAccounts.size})", "Transferts", "Dettes & Créances", "Consolidé (Lecture)").forEachIndexed { idx, label ->
                        Tab(
                            selected = activeTab == idx,
                            onClick = { activeTab = idx },
                            text = { Text(label) }
                        )
                    }
                }
            }

            when (activeTab) {
                0 -> {
                    val displayedTransactions = orgTransactions.filter { txTypeFilter == null || it.type == txTypeFilter }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = txTypeFilter == null,
                                onClick = { txTypeFilter = null },
                                label = { Text("Toutes (${orgTransactions.size})") }
                            )
                            FilterChip(
                                selected = txTypeFilter == "RECETTE",
                                onClick = { txTypeFilter = "RECETTE" },
                                label = { Text("Recettes") }
                            )
                            FilterChip(
                                selected = txTypeFilter == "DEPENSE",
                                onClick = { txTypeFilter = "DEPENSE" },
                                label = { Text("Dépenses") }
                            )
                        }
                    }
                    if (displayedTransactions.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "Aucune opération pour ${activeOrg?.name}",
                                message = "Enregistrez une recette ou une dépense avec justificatif, motif et compte dédié.",
                                icon = Icons.Default.ReceiptLong
                            )
                        }
                    } else {
                        items(displayedTransactions, key = { it.id }) { tx ->
                            val accName = state.accounts.firstOrNull { it.id == tx.accountId }?.name ?: "Compte"
                            val isRec = tx.type == "RECETTE"
                            ElevatedCard(shape = RoundedCornerShape(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(tx.motif, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            text = "${TangaryDateUtil.fromEpochDay(tx.dateEpochDay).toFrenchShort()} • $accName • ${tx.category}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (tx.counterparty.isNotBlank() || tx.reference.isNotBlank()) {
                                            Text(
                                                text = listOfNotNull(
                                                    tx.counterparty.takeIf { it.isNotBlank() }?.let { if (isRec) "Source : $it" else "Bénéf. : $it" },
                                                    tx.reference.takeIf { it.isNotBlank() }?.let { "Réf : $it" }
                                                ).joinToString(" • "),
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = (if (isRec) "+" else "-") + AriaryFormatter.format(tx.amountAr),
                                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold),
                                            color = if (isRec) Emerald600 else SemanticError
                                        )
                                        IconButton(onClick = { txToDelete = tx }, modifier = Modifier.size(32.dp)) {
                                            Icon(Icons.Default.Delete, contentDescription = "Supprimer opération", tint = SoftGray500, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    item {
                        FilledTonalButton(onClick = { showAddAccountDialog = true }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Créer un compte bancaire / caisse / épargne pour ${activeOrg?.name}")
                        }
                    }
                    items(orgAccounts, key = { it.id }) { acc ->
                        ElevatedCard(shape = RoundedCornerShape(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(acc.name, style = MaterialTheme.typography.titleSmall)
                                    Text("${acc.accountType} ${acc.accountNumber}".trim(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(
                                    text = AriaryFormatter.format(acc.currentBalanceAr),
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold),
                                    color = if (acc.currentBalanceAr >= 0) Emerald700 else SemanticError
                                )
                            }
                        }
                    }
                }

                2 -> {
                    item {
                        FilledTonalButton(onClick = { showTransferDialog = true }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.AutoMirrored.Filled.CompareArrows, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Nouveau transfert (interne ou inter-organisations validé)")
                        }
                    }
                    if (orgTransfers.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "Aucun transfert enregistré",
                                message = "Les transferts déplacent des fonds entre caisses/comptes sans jamais gonfler vos recettes ou dépenses."
                            )
                        }
                    } else {
                        items(orgTransfers, key = { it.id }) { tr ->
                            val srcAcc = state.accounts.firstOrNull { it.id == tr.sourceAccountId }?.name ?: "?"
                            val dstAcc = state.accounts.firstOrNull { it.id == tr.destinationAccountId }?.name ?: "?"
                            ElevatedCard(shape = RoundedCornerShape(16.dp)) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(tr.motif, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            AriaryFormatter.format(tr.amountAr),
                                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold),
                                            color = MidnightBlue600
                                        )
                                    }
                                    Text("$srcAcc  →  $dstAcc", style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        text = "${TangaryDateUtil.fromEpochDay(tr.dateEpochDay).toFrenchShort()} • " +
                                            if (tr.isCrossOrganization) "Inter-organisations (Validé)" else "Transfert interne",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (tr.isCrossOrganization) Gold600 else Emerald600
                                    )
                                }
                            }
                        }
                    }
                }

                3 -> {
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(onClick = { showDebtDialog = true }, modifier = Modifier.weight(1f)) {
                                Text("+ Dette / Emprunt")
                            }
                            FilledTonalButton(onClick = { showReceivableDialog = true }, modifier = Modifier.weight(1f)) {
                                Text("+ Créance / Prêt")
                            }
                        }
                    }
                    if (orgDebts.isNotEmpty()) {
                        item { Text("Dettes & Emprunts (${orgDebts.size})", style = MaterialTheme.typography.titleMedium) }
                        items(orgDebts, key = { "d_${it.id}" }) { debt ->
                            DebtCard(
                                debt = debt,
                                accounts = orgAccounts,
                                onPay = { amt, accId -> onPayDebt(debt.id, amt, accId, state.selectedCalendarDate.toEpochDay()) },
                                onDelete = { onDeleteDebt(debt.id) }
                            )
                        }
                    }
                    if (orgReceivables.isNotEmpty()) {
                        item { Text("Créances & Prêts (${orgReceivables.size})", style = MaterialTheme.typography.titleMedium) }
                        items(orgReceivables, key = { "r_${it.id}" }) { rec ->
                            ReceivableCard(
                                receivable = rec,
                                accounts = orgAccounts,
                                onCollect = { amt, accId -> onCollectReceivable(rec.id, amt, accId, state.selectedCalendarDate.toEpochDay()) },
                                onDelete = { onDeleteReceivable(rec.id) }
                            )
                        }
                    }
                    if (orgDebts.isEmpty() && orgReceivables.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "Aucune dette ni créance",
                                message = "Suivez vos emprunts, prêts, remboursements, intérêts et échéances en Ariary."
                            )
                        }
                    }
                }

                4 -> {
                    item {
                        ElevatedCard(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.elevatedCardColors(containerColor = Gold100.copy(alpha = 0.45f))
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Consultation Globale Consolidée (Lecture seule)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "Ce tableau consolide l'état de toutes les organisations sans jamais fusionner ni mélanger leurs comptabilités d'origine.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                    items(state.organizations, key = { "cons_${it.id}" }) { org ->
                        val accs = state.accounts.filter { it.organizationId == org.id }
                        val txs = state.transactions.filter { it.organizationId == org.id }
                        val bal = accs.sumOf { it.currentBalanceAr }
                        val rec = txs.filter { it.type == "RECETTE" }.sumOf { it.amountAr }
                        val dep = txs.filter { it.type == "DEPENSE" }.sumOf { it.amountAr }
                        ElevatedCard(shape = RoundedCornerShape(16.dp)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(org.name, style = MaterialTheme.typography.titleMedium)
                                    Text(AriaryFormatter.format(bal), style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold), color = Emerald700)
                                }
                                Text("Recettes : ${AriaryFormatter.format(rec)} • Dépenses : ${AriaryFormatter.format(dep)} • ${accs.size} compte(s)", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddOrgDialog) {
        AddOrganizationDialog(
            onCreate = { name, type, desc ->
                onCreateOrganization(name, type, desc, 0xFF0F8B6D)
                showAddOrgDialog = false
            },
            onDismiss = { showAddOrgDialog = false }
        )
    }

    if (showAddAccountDialog) {
        AddAccountDialog(
            orgName = activeOrg?.name ?: "",
            onCreate = { name, type, bal, num, notes ->
                onCreateAccount(activeOrgId, name, type, bal, num, notes)
                showAddAccountDialog = false
            },
            onDismiss = { showAddAccountDialog = false }
        )
    }

    if (showTxDialog) {
        AddTransactionDialog(
            state = state,
            organizationId = activeOrgId,
            accounts = orgAccounts,
            initialType = txInitialType,
            onSave = {
                onRecordTransaction(it)
                showTxDialog = false
            },
            onDismiss = { showTxDialog = false }
        )
    }

    if (showTransferDialog) {
        TransferDialog(
            state = state,
            defaultOrgId = activeOrgId,
            onExecute = { srcId, dstId, amt, day, motif, ref, validated ->
                onExecuteTransfer(srcId, dstId, amt, day, motif, ref, validated)
                showTransferDialog = false
            },
            onDismiss = { showTransferDialog = false }
        )
    }

    if (showDebtDialog) {
        AddDebtOrReceivableDialog(
            isDebt = true,
            defaultDate = state.selectedCalendarDate,
            onSaveDebt = { creditor, motif, principal, interest, due ->
                onSaveDebt(
                    DebtEntity(
                        organizationId = activeOrgId,
                        creditorName = creditor,
                        motif = motif,
                        principalAmountAr = principal,
                        interestAmountAr = interest,
                        startEpochDay = state.selectedCalendarDate.toEpochDay(),
                        dueEpochDay = due.toEpochDay()
                    )
                )
                showDebtDialog = false
            },
            onSaveReceivable = { _, _, _, _, _ -> },
            onDismiss = { showDebtDialog = false }
        )
    }

    if (showReceivableDialog) {
        AddDebtOrReceivableDialog(
            isDebt = false,
            defaultDate = state.selectedCalendarDate,
            onSaveDebt = { _, _, _, _, _ -> },
            onSaveReceivable = { debtor, motif, principal, interest, due ->
                onSaveReceivable(
                    ReceivableEntity(
                        organizationId = activeOrgId,
                        debtorName = debtor,
                        motif = motif,
                        principalAmountAr = principal,
                        interestAmountAr = interest,
                        startEpochDay = state.selectedCalendarDate.toEpochDay(),
                        dueEpochDay = due.toEpochDay()
                    )
                )
                showReceivableDialog = false
            },
            onDismiss = { showReceivableDialog = false }
        )
    }

    if (txToDelete != null) {
        ConfirmDeleteDialog(
            message = "Supprimer cette opération de ${AriaryFormatter.format(txToDelete?.amountAr ?: 0L)} ? Le solde du compte sera ajusté.",
            onConfirm = {
                txToDelete?.let { onDeleteTransaction(it.id) }
                txToDelete = null
            },
            onDismiss = { txToDelete = null }
        )
    }
}

@Composable
private fun DebtCard(
    debt: DebtEntity,
    accounts: List<FinancialAccountEntity>,
    onPay: (Long, Long?) -> Unit,
    onDelete: () -> Unit
) {
    var showPayDialog by remember { mutableStateOf(false) }
    ElevatedCard(shape = RoundedCornerShape(16.dp)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(debt.creditorName, style = MaterialTheme.typography.titleSmall)
                Text(debt.status, style = MaterialTheme.typography.labelMedium, color = if (debt.status == "SOLDE") Emerald600 else Gold600)
            }
            Text(debt.motif, style = MaterialTheme.typography.bodySmall)
            Text(
                "Total : ${AriaryFormatter.format(debt.totalDueAr)} • Payé : ${AriaryFormatter.format(debt.paidAmountAr)} • Reste : ${AriaryFormatter.format(debt.remainingAr)}",
                style = MaterialTheme.typography.labelSmall
            )
            Text("Échéance : ${TangaryDateUtil.fromEpochDay(debt.dueEpochDay).toFrenchShort()}", style = MaterialTheme.typography.labelSmall)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                if (debt.remainingAr > 0L) {
                    TextButton(onClick = { showPayDialog = true }) { Text("Rembourser") }
                }
                TextButton(onClick = onDelete) { Text("Supprimer", color = SemanticError) }
            }
        }
    }
    if (showPayDialog) {
        PartialSettlementDialog(
            title = "Rembourser ${debt.creditorName}",
            maxAmountAr = debt.remainingAr,
            accounts = accounts,
            onConfirm = { amt, accId ->
                onPay(amt, accId)
                showPayDialog = false
            },
            onDismiss = { showPayDialog = false }
        )
    }
}

@Composable
private fun ReceivableCard(
    receivable: ReceivableEntity,
    accounts: List<FinancialAccountEntity>,
    onCollect: (Long, Long?) -> Unit,
    onDelete: () -> Unit
) {
    var showCollectDialog by remember { mutableStateOf(false) }
    ElevatedCard(shape = RoundedCornerShape(16.dp)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(receivable.debtorName, style = MaterialTheme.typography.titleSmall)
                Text(receivable.status, style = MaterialTheme.typography.labelMedium, color = if (receivable.status == "RECOUVRE") Emerald600 else SemanticInfo)
            }
            Text(receivable.motif, style = MaterialTheme.typography.bodySmall)
            Text(
                "Total : ${AriaryFormatter.format(receivable.totalExpectedAr)} • Encaissé : ${AriaryFormatter.format(receivable.collectedAmountAr)} • Reste : ${AriaryFormatter.format(receivable.remainingAr)}",
                style = MaterialTheme.typography.labelSmall
            )
            Text("Échéance : ${TangaryDateUtil.fromEpochDay(receivable.dueEpochDay).toFrenchShort()}", style = MaterialTheme.typography.labelSmall)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                if (receivable.remainingAr > 0L) {
                    TextButton(onClick = { showCollectDialog = true }) { Text("Encaisser") }
                }
                TextButton(onClick = onDelete) { Text("Supprimer", color = SemanticError) }
            }
        }
    }
    if (showCollectDialog) {
        PartialSettlementDialog(
            title = "Encaisser de ${receivable.debtorName}",
            maxAmountAr = receivable.remainingAr,
            accounts = accounts,
            onConfirm = { amt, accId ->
                onCollect(amt, accId)
                showCollectDialog = false
            },
            onDismiss = { showCollectDialog = false }
        )
    }
}

@Composable
private fun PartialSettlementDialog(
    title: String,
    maxAmountAr: Long,
    accounts: List<FinancialAccountEntity>,
    onConfirm: (Long, Long?) -> Unit,
    onDismiss: () -> Unit
) {
    var amountText by remember { mutableStateOf(maxAmountAr.toString()) }
    var selectedAccountId by remember { mutableStateOf(accounts.firstOrNull()?.id) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AriaryAmountField(valueText = amountText, onValueChange = { amountText = it }, label = "Montant (Ar)")
                Text("Compte concerné :", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    accounts.forEach { acc ->
                        FilterChip(selected = selectedAccountId == acc.id, onClick = { selectedAccountId = acc.id }, label = { Text(acc.name) })
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val amt = AriaryFormatter.parseToLong(amountText) ?: 0L
                if (amt > 0L) onConfirm(amt, selectedAccountId)
            }) { Text("Valider") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}

@Composable
private fun AddOrganizationDialog(
    onCreate: (String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("ASSOCIATION") }
    var desc by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nouvel espace organisationnel") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nom de l'organisation *") }, singleLine = true)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("ASSOCIATION", "ENTREPRISE", "EGLISE", "ECOLE", "AUTRE").forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t) })
                    }
                }
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") })
            }
        },
        confirmButton = {
            Button(onClick = { if (name.isNotBlank()) onCreate(name, type, desc) }) { Text("Créer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}

@Composable
private fun AddAccountDialog(
    orgName: String,
    onCreate: (String, String, Long, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("BANQUE") }
    var initialBal by remember { mutableStateOf("0") }
    var number by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nouveau compte • $orgName") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nom du compte / caisse *") }, singleLine = true)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("CAISSE", "BANQUE", "EPARGNE", "MOBILE_MONEY").forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t) })
                    }
                }
                AriaryAmountField(valueText = initialBal, onValueChange = { initialBal = it }, label = "Solde initial (Ar)")
                OutlinedTextField(value = number, onValueChange = { number = it }, label = { Text("Numéro / Référence") }, singleLine = true)
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") })
            }
        },
        confirmButton = {
            Button(onClick = {
                val bal = AriaryFormatter.parseToLong(initialBal) ?: 0L
                if (name.isNotBlank()) onCreate(name, type, bal, number, notes)
            }) { Text("Créer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}

@Composable
private fun AddTransactionDialog(
    state: TangaryUiState,
    organizationId: Long,
    accounts: List<FinancialAccountEntity>,
    initialType: String,
    onSave: (TransactionEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var type by remember { mutableStateOf(initialType) }
    var accountId by remember { mutableStateOf(accounts.firstOrNull()?.id ?: 0L) }
    var date by remember { mutableStateOf(state.selectedCalendarDate) }
    var amountText by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(if (initialType == "RECETTE") "Cotisations & Dons" else "Matériel & Équipement") }
    var counterparty by remember { mutableStateOf("") }
    var motif by remember { mutableStateOf("") }
    var justification by remember { mutableStateOf("") }
    var reference by remember { mutableStateOf("") }
    var projectId by remember { mutableStateOf<Long?>(null) }
    var planId by remember { mutableStateOf<Long?>(null) }

    val orgProjects = state.projects.filter { it.organizationId == organizationId }
    val orgPlans = state.financialPlans.filter { it.organizationId == organizationId }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (type == "RECETTE") "Nouvelle Recette" else "Nouvelle Dépense") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = type == "RECETTE", onClick = { type = "RECETTE" }, label = { Text("Recette") })
                    FilterChip(selected = type == "DEPENSE", onClick = { type = "DEPENSE" }, label = { Text("Dépense") })
                }
                Text("Compte de l'organisation :", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    accounts.forEach { acc ->
                        FilterChip(selected = accountId == acc.id, onClick = { accountId = acc.id }, label = { Text(acc.name) })
                    }
                }
                DateStepperField(label = "Date de l'opération", date = date, onDateChange = { date = it })
                AriaryAmountField(valueText = amountText, onValueChange = { amountText = it }, modifier = Modifier.testTag("tx_amount_input"))
                OutlinedTextField(value = motif, onValueChange = { motif = it }, label = { Text("Motif *") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("tx_motif_input"))
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Catégorie") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = counterparty,
                    onValueChange = { counterparty = it },
                    label = { Text(if (type == "RECETTE") "Source" else "Bénéficiaire") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(value = justification, onValueChange = { justification = it }, label = { Text("Justification / Description") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = reference, onValueChange = { reference = it }, label = { Text("Référence / N° Pièce") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                if (orgProjects.isNotEmpty()) {
                    Text("Projet associé (optionnel)", style = MaterialTheme.typography.labelMedium)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = projectId == null, onClick = { projectId = null }, label = { Text("Aucun") })
                        orgProjects.forEach { p ->
                            FilterChip(selected = projectId == p.id, onClick = { projectId = p.id }, label = { Text(p.name) })
                        }
                    }
                }
                if (orgPlans.isNotEmpty()) {
                    Text("Prévision budgétaire liée (sans double comptage)", style = MaterialTheme.typography.labelMedium)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = planId == null, onClick = { planId = null }, label = { Text("Aucune") })
                        orgPlans.forEach { pl ->
                            FilterChip(selected = planId == pl.id, onClick = { planId = pl.id }, label = { Text(pl.name) })
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = AriaryFormatter.parseToLong(amountText) ?: 0L
                    if (amt > 0L && motif.isNotBlank() && accountId > 0L) {
                        onSave(
                            TransactionEntity(
                                organizationId = organizationId,
                                accountId = accountId,
                                type = type,
                                dateEpochDay = date.toEpochDay(),
                                amountAr = amt,
                                category = category.trim().ifEmpty { "Général" },
                                counterparty = counterparty.trim(),
                                motif = motif.trim(),
                                justification = justification.trim(),
                                reference = reference.trim(),
                                projectId = projectId,
                                financialPlanId = planId
                            )
                        )
                    }
                },
                modifier = Modifier.testTag("save_tx_button")
            ) { Text("Enregistrer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}

@Composable
private fun TransferDialog(
    state: TangaryUiState,
    defaultOrgId: Long,
    onExecute: (Long, Long, Long, Long, String, String, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val orgAccounts = state.accounts.filter { it.organizationId == defaultOrgId }
    var srcAccId by remember { mutableStateOf(orgAccounts.firstOrNull()?.id ?: state.accounts.firstOrNull()?.id ?: 0L) }
    var dstAccId by remember { mutableStateOf(state.accounts.firstOrNull { it.id != srcAccId }?.id ?: 0L) }
    var amountText by remember { mutableStateOf("") }
    var motif by remember { mutableStateOf("Transfert de trésorerie") }
    var reference by remember { mutableStateOf("") }
    var crossValidated by remember { mutableStateOf(false) }

    val srcOrgId = state.accounts.firstOrNull { it.id == srcAccId }?.organizationId
    val dstOrgId = state.accounts.firstOrNull { it.id == dstAccId }?.organizationId
    val isCross = srcOrgId != null && dstOrgId != null && srcOrgId != dstOrgId

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Transfert entre comptes") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Compte source :", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.accounts.forEach { acc ->
                        val orgName = state.organizations.firstOrNull { it.id == acc.organizationId }?.name ?: ""
                        FilterChip(selected = srcAccId == acc.id, onClick = { srcAccId = acc.id }, label = { Text("${acc.name} [$orgName]") })
                    }
                }
                Text("Compte destinataire :", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.accounts.filter { it.id != srcAccId }.forEach { acc ->
                        val orgName = state.organizations.firstOrNull { it.id == acc.organizationId }?.name ?: ""
                        FilterChip(selected = dstAccId == acc.id, onClick = { dstAccId = acc.id }, label = { Text("${acc.name} [$orgName]") })
                    }
                }
                AriaryAmountField(valueText = amountText, onValueChange = { amountText = it })
                OutlinedTextField(value = motif, onValueChange = { motif = it }, label = { Text("Motif") }, singleLine = true)
                OutlinedTextField(value = reference, onValueChange = { reference = it }, label = { Text("Référence") }, singleLine = true)
                if (isCross) {
                    Surface(color = Gold100, shape = RoundedCornerShape(10.dp)) {
                        Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = crossValidated, onCheckedChange = { crossValidated = it })
                            Text(
                                "Je valide explicitement ce transfert inter-organisations.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MidnightBlue900
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = AriaryFormatter.parseToLong(amountText) ?: 0L
                    if (amt > 0L && srcAccId > 0L && dstAccId > 0L && (!isCross || crossValidated)) {
                        onExecute(srcAccId, dstAccId, amt, state.selectedCalendarDate.toEpochDay(), motif, reference, crossValidated)
                    }
                }
            ) { Text("Exécuter") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}

@Composable
private fun AddDebtOrReceivableDialog(
    isDebt: Boolean,
    defaultDate: com.example.core.date.TangaryDate,
    onSaveDebt: (String, String, Long, Long, com.example.core.date.TangaryDate) -> Unit,
    onSaveReceivable: (String, String, Long, Long, com.example.core.date.TangaryDate) -> Unit,
    onDismiss: () -> Unit
) {
    var party by remember { mutableStateOf("") }
    var motif by remember { mutableStateOf("") }
    var principalText by remember { mutableStateOf("") }
    var interestText by remember { mutableStateOf("0") }
    var dueDate by remember { mutableStateOf(defaultDate.plusMonths(1)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isDebt) "Nouvelle Dette / Emprunt" else "Nouvelle Créance / Prêt") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = party,
                    onValueChange = { party = it },
                    label = { Text(if (isDebt) "Créancier *" else "Débiteur *") },
                    singleLine = true
                )
                OutlinedTextField(value = motif, onValueChange = { motif = it }, label = { Text("Motif *") }, singleLine = true)
                AriaryAmountField(valueText = principalText, onValueChange = { principalText = it }, label = "Capital (Ar)")
                AriaryAmountField(valueText = interestText, onValueChange = { interestText = it }, label = "Intérêts (Ar)")
                DateStepperField(label = "Date d'échéance", date = dueDate, onDateChange = { dueDate = it })
            }
        },
        confirmButton = {
            Button(onClick = {
                val p = AriaryFormatter.parseToLong(principalText) ?: 0L
                val i = AriaryFormatter.parseToLong(interestText) ?: 0L
                if (party.isNotBlank() && motif.isNotBlank() && p > 0L) {
                    if (isDebt) onSaveDebt(party.trim(), motif.trim(), p, i, dueDate)
                    else onSaveReceivable(party.trim(), motif.trim(), p, i, dueDate)
                }
            }) { Text("Enregistrer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}
