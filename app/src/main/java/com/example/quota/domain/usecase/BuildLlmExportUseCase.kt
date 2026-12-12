package com.example.quota.domain.usecase

import com.example.quota.domain.model.Account
import com.example.quota.domain.model.BudgetSnapshot
import com.example.quota.domain.model.Frequency
import com.example.quota.domain.model.Goal
import com.example.quota.domain.model.INTERNAL_CATEGORY_BALANCE_ADJUSTMENT
import com.example.quota.domain.model.INTERNAL_CATEGORY_GOAL
import com.example.quota.domain.model.INTERNAL_CATEGORY_INCOME
import com.example.quota.domain.model.INTERNAL_CATEGORY_INCOME_DISTRIBUTED
import com.example.quota.domain.model.INTERNAL_CATEGORY_INCOME_TODAY
import com.example.quota.domain.model.Period
import com.example.quota.domain.model.RegularPayment
import com.example.quota.domain.model.Transaction
import com.example.quota.domain.model.categoryTotals
import com.example.quota.domain.model.TransactionType
import com.example.quota.domain.repository.AccountRepository
import com.example.quota.domain.repository.GoalRepository
import com.example.quota.domain.repository.PeriodRepository
import com.example.quota.domain.repository.RegularPaymentRepository
import com.example.quota.domain.repository.TransactionRepository
import kotlinx.coroutines.flow.first
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class LlmExportScope {
    ALL_HISTORY,
    CURRENT_PERIOD
}

data class LlmExportReport(
    val text: String,
    val transactionCount: Int,
    val accountCount: Int,
    val subscriptionCount: Int,
    val totalAccountsBalance: Int
)

class BuildLlmExportUseCase(
    private val periodRepository: PeriodRepository,
    private val transactionRepository: TransactionRepository,
    private val accountRepository: AccountRepository,
    private val regularPaymentRepository: RegularPaymentRepository,
    private val goalRepository: GoalRepository,
    private val getBudgetSnapshotUseCase: GetBudgetSnapshotUseCase,
    private val nowMillis: () -> Long = { System.currentTimeMillis() }
) {
    suspend operator fun invoke(
        scope: LlmExportScope = LlmExportScope.ALL_HISTORY,
        includePrompt: Boolean = true,
        language: String = "ru"
    ): LlmExportReport {
        val activePeriod = periodRepository.getActivePeriod().first()
        val snapshot = getBudgetSnapshotUseCase().first()
        val accounts = accountRepository.getAllAccounts().first()
        val subscriptions = regularPaymentRepository.getAll().first()
        val goals = goalRepository.getGoals().first()
        val transactions = when (scope) {
            LlmExportScope.ALL_HISTORY -> transactionRepository.getAllTransactions().first()
            LlmExportScope.CURRENT_PERIOD -> {
                if (activePeriod != null) {
                    transactionRepository.getTransactionsByPeriod(activePeriod.id).first()
                } else {
                    emptyList()
                }
            }
        }.sortedByDescending { it.timestamp }

        val text = formatReport(
            activePeriod = activePeriod,
            snapshot = snapshot,
            accounts = accounts,
            subscriptions = subscriptions,
            goals = goals,
            transactions = transactions,
            scope = scope,
            includePrompt = includePrompt,
            isRu = language.lowercase(Locale.ROOT).startsWith("ru")
        )

        return LlmExportReport(
            text = text,
            transactionCount = transactions.size,
            accountCount = accounts.size,
            subscriptionCount = subscriptions.size,
            totalAccountsBalance = accounts.sumOf { it.balance }
        )
    }

    internal fun formatReport(
        activePeriod: Period?,
        snapshot: BudgetSnapshot?,
        accounts: List<Account>,
        subscriptions: List<RegularPayment>,
        goals: List<Goal>,
        transactions: List<Transaction>,
        scope: LlmExportScope,
        includePrompt: Boolean,
        isRu: Boolean
    ): String {
        val dateFormat = SimpleDateFormat("dd.MM.yyyy", Locale.US)
        val dateTimeFormat = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.US)
        val accountsById = accounts.associateBy { it.id }

        val sb = StringBuilder()

        if (includePrompt) {
            if (isRu) {
                sb.appendLine("Проанализируй мои личные финансы из приложения Quota: оцени остатки по счетам, регулярные подписки, структуру трат по категориям и счетам, найди лишние расходы и дай конкретные рекомендации по бюджету.")
            } else {
                sb.appendLine("Analyze my personal finances exported from Quota: review account balances, recurring subscriptions, spending breakdown by category and account, spot anomalies, and provide actionable budgeting advice.")
            }
            sb.appendLine()
        }

        val generatedAt = dateTimeFormat.format(Date(nowMillis()))
        val scopeLabel = if (isRu) {
            when (scope) {
                LlmExportScope.ALL_HISTORY -> "Вся история"
                LlmExportScope.CURRENT_PERIOD -> "Текущий период"
            }
        } else {
            when (scope) {
                LlmExportScope.ALL_HISTORY -> "All history"
                LlmExportScope.CURRENT_PERIOD -> "Current period"
            }
        }

        sb.appendLine(if (isRu) "# Финансовый отчёт Quota" else "# Quota Financial Export")
        sb.appendLine(if (isRu) "- Дата выгрузки: $generatedAt" else "- Exported at: $generatedAt")
        sb.appendLine(if (isRu) "- Охват истории: $scopeLabel" else "- Scope: $scopeLabel")
        sb.appendLine()

        // 1. Budget Summary
        sb.appendLine(if (isRu) "## 1. Остаток средств и бюджет" else "## 1. Budget & Remaining Balance")
        if (activePeriod != null && snapshot != null) {
            val startStr = dateFormat.format(Date(activePeriod.startDate))
            val endStr = dateFormat.format(Date(activePeriod.endDate))
            if (isRu) {
                sb.appendLine("- Активный период: $startStr — $endStr (осталось дней: ${snapshot.remainingDays})")
                sb.appendLine("- Стартовый бюджет периода: ${formatNumber(snapshot.periodTotalAmount)}")
                sb.appendLine("- Текущий остаток бюджета: ${formatNumber(snapshot.remainingAmount)}")
                sb.appendLine("- Дневной лимит: ${formatNumber(snapshot.dailyLimit)}")
                sb.appendLine("- Доступно на сегодня: ${formatNumber(snapshot.todayRemainingAmount)}")
                sb.appendLine("- Расходы за период: ${formatNumber(snapshot.expenses)}")
                sb.appendLine("- Пополнения за период: ${formatNumber(snapshot.incomes)}")
                sb.appendLine("- Переводы в цели: ${formatNumber(snapshot.goalTransfers)}")
                sb.appendLine("- Резерв на активные подписки: ${formatNumber(snapshot.regularPaymentDeduction)}")
            } else {
                sb.appendLine("- Active period: $startStr — $endStr (remaining days: ${snapshot.remainingDays})")
                sb.appendLine("- Period starting budget: ${formatNumber(snapshot.periodTotalAmount)}")
                sb.appendLine("- Current remaining budget: ${formatNumber(snapshot.remainingAmount)}")
                sb.appendLine("- Daily limit: ${formatNumber(snapshot.dailyLimit)}")
                sb.appendLine("- Available today: ${formatNumber(snapshot.todayRemainingAmount)}")
                sb.appendLine("- Period expenses: ${formatNumber(snapshot.expenses)}")
                sb.appendLine("- Period top-ups: ${formatNumber(snapshot.incomes)}")
                sb.appendLine("- Goal transfers: ${formatNumber(snapshot.goalTransfers)}")
                sb.appendLine("- Active subscriptions reserve: ${formatNumber(snapshot.regularPaymentDeduction)}")
            }
        } else {
            sb.appendLine(if (isRu) "- Нет активного бюджетного периода" else "- No active budget period")
        }
        sb.appendLine()

        // 2. Accounts distribution & spending per account
        sb.appendLine(if (isRu) "## 2. Распределение по счетам" else "## 2. Accounts & Balances")
        val totalAccountsBalance = accounts.sumOf { it.balance.toLong() }
        val positiveTotal = accounts.filter { it.balance > 0 }.sumOf { it.balance.toLong() }
        val defaultAccount = accounts.firstOrNull { it.isDefault }
        val savingsTotal = accounts.filter { !it.isDefault }.sumOf { it.balance.toLong() }
        if (accounts.isEmpty()) {
            sb.appendLine(if (isRu) "- Счета не настроены" else "- No accounts configured")
        } else {
            sb.appendLine(
                if (isRu) "- Всего на счетах: ${formatNumber(totalAccountsBalance)}"
                else "- Total across accounts: ${formatNumber(totalAccountsBalance)}"
            )
            if (defaultAccount != null) {
                sb.appendLine(
                    if (isRu) "- Основной счёт (бюджет): ${defaultAccount.name} — ${formatNumber(defaultAccount.balance)}"
                    else "- Main account (budget): ${defaultAccount.name} — ${formatNumber(defaultAccount.balance)}"
                )
                sb.appendLine(
                    if (isRu) "- Накопления (остальные счета): ${formatNumber(savingsTotal)}"
                    else "- Savings (other accounts): ${formatNumber(savingsTotal)}"
                )
            }
            accounts.forEach { account ->
                val spentFromAccount = transactions
                    .filter { it.accountId == account.id && (it.type == TransactionType.EXPENSE || it.type == TransactionType.GOAL_TRANSFER) && it.category != INTERNAL_CATEGORY_BALANCE_ADJUSTMENT }
                    .sumOf { it.amount.toLong() }
                val incomeToAccount = transactions
                    .filter { it.accountId == account.id && it.type == TransactionType.INCOME && it.category != INTERNAL_CATEGORY_BALANCE_ADJUSTMENT }
                    .sumOf { it.amount.toLong() }
                val sharePct = if (positiveTotal > 0L && account.balance > 0) {
                    ((account.balance.toLong() * 100L) / positiveTotal).toInt()
                } else 0
                val roleTag = if (account.isDefault) {
                    if (isRu) " [основной / бюджет]" else " [default / main budget]"
                } else {
                    if (isRu) " [накопления]" else " [savings]"
                }
                if (isRu) {
                    sb.appendLine("- ${account.icon} ${account.name}$roleTag: остаток ${formatNumber(account.balance)} ($sharePct%) | списано ${formatNumber(spentFromAccount)} | пополнено ${formatNumber(incomeToAccount)}")
                } else {
                    sb.appendLine("- ${account.icon} ${account.name}$roleTag: balance ${formatNumber(account.balance)} ($sharePct%) | spent ${formatNumber(spentFromAccount)} | topped up ${formatNumber(incomeToAccount)}")
                }
            }
            val unassignedSpent = transactions
                .filter {
                    (it.accountId == null || it.accountId !in accountsById) &&
                        (it.type == TransactionType.EXPENSE || it.type == TransactionType.GOAL_TRANSFER) &&
                        it.category != INTERNAL_CATEGORY_BALANCE_ADJUSTMENT
                }
                .sumOf { it.amount.toLong() }
            if (unassignedSpent > 0L) {
                sb.appendLine(
                    if (isRu) "- Без указания счёта / удалённые счета: списано ${formatNumber(unassignedSpent)}"
                    else "- Unassigned / deleted accounts: spent ${formatNumber(unassignedSpent)}"
                )
            }
        }
        sb.appendLine()

        // 3. Subscriptions / Regular payments
        sb.appendLine(if (isRu) "## 3. Ежемесячные траты и подписки" else "## 3. Subscriptions & Regular Payments")
        if (subscriptions.isEmpty()) {
            sb.appendLine(if (isRu) "- Подписки не добавлены" else "- No subscriptions configured")
        } else {
            val activeSum = subscriptions.filter { it.isActive }.sumOf { it.amount.toLong() }
            sb.appendLine(
                if (isRu) "- Сумма активных подписок: ${formatNumber(activeSum)}"
                else "- Active subscriptions total: ${formatNumber(activeSum)}"
            )
            subscriptions.forEach { sub ->
                val freqStr = formatFrequency(sub.frequency, sub.billingDay, isRu)
                val statusStr = if (sub.isActive) (if (isRu) "активна" else "active") else (if (isRu) "пауза" else "paused")
                val accountName = sub.accountId?.let { accountsById[it]?.name } ?: (if (isRu) "не указан" else "not set")
                val catName = formatCategory(sub.category, isRu)
                if (isRu) {
                    sb.appendLine("- ${sub.name}: ${formatNumber(sub.amount)} | $freqStr | категория: $catName | счёт: $accountName | статус: $statusStr")
                } else {
                    sb.appendLine("- ${sub.name}: ${formatNumber(sub.amount)} | $freqStr | category: $catName | account: $accountName | status: $statusStr")
                }
            }
        }
        sb.appendLine()

        // 4. Expenses by category
        sb.appendLine(if (isRu) "## 4. Траты по категориям" else "## 4. Expenses by Category")
        val userExpenses = transactions.filter {
            it.type == TransactionType.EXPENSE && it.category != INTERNAL_CATEGORY_BALANCE_ADJUSTMENT
        }
        val totalUserExpenses = userExpenses.sumOf { it.amount.toLong() }
        if (userExpenses.isEmpty()) {
            sb.appendLine(if (isRu) "- Расходов нет" else "- No expenses")
        } else {
            sb.appendLine(
                if (isRu) "- Всего расходов: ${formatNumber(totalUserExpenses)}"
                else "- Total expenses: ${formatNumber(totalUserExpenses)}"
            )
            userExpenses.categoryTotals()
                .entries
                .sortedByDescending { it.value }
                .forEach { (category, sum) ->
                    val pct = if (totalUserExpenses > 0L) ((sum * 100L) / totalUserExpenses).toInt() else 0
                    sb.appendLine("- ${formatCategory(category, isRu)}: ${formatNumber(sum)} ($pct%)")
                }
        }
        sb.appendLine()

        // 5. Goals
        if (goals.isNotEmpty()) {
            sb.appendLine(if (isRu) "## 5. Цели накопления" else "## 5. Savings Goals")
            goals.forEach { goal ->
                val pct = if (goal.targetAmount > 0) ((goal.currentAmount.toLong() * 100L) / goal.targetAmount).toInt() else 0
                sb.appendLine("- ${goal.icon ?: "🎯"} ${goal.name}: ${formatNumber(goal.currentAmount)} / ${formatNumber(goal.targetAmount)} ($pct%)")
            }
            sb.appendLine()
        }

        // 6. Full Transaction History
        val historySectionNum = if (goals.isNotEmpty()) 6 else 5
        sb.appendLine(
            if (isRu) "## $historySectionNum. История операций (${transactions.size})"
            else "## $historySectionNum. Transaction History (${transactions.size})"
        )
        if (transactions.isEmpty()) {
            sb.appendLine(if (isRu) "- Операций пока нет" else "- No transactions yet")
        } else {
            transactions.forEach { tx ->
                val dt = dateTimeFormat.format(Date(tx.timestamp))
                val sign = when (tx.type) {
                    TransactionType.INCOME -> "+"
                    TransactionType.EXPENSE, TransactionType.GOAL_TRANSFER -> "-"
                }
                val typeLabel = when (tx.type) {
                    TransactionType.EXPENSE -> if (isRu) "Расход" else "Expense"
                    TransactionType.INCOME -> if (isRu) "Пополнение" else "Income"
                    TransactionType.GOAL_TRANSFER -> if (isRu) "Цель" else "Goal"
                }
                val catLabel = if (tx.additionalCategories.isEmpty()) {
                    formatCategory(tx.category, isRu)
                } else {
                    tx.categoryShares().entries.joinToString(", ") { (name, amount) ->
                        "${formatCategory(name, isRu)}: ${formatNumber(amount)}"
                    }
                }
                val accLabel = tx.accountId?.let { accountsById[it]?.name } ?: (if (isRu) "Без счёта" else "No account")
                val notePart = if (!tx.note.isNullOrBlank()) " | ${tx.note}" else ""
                sb.appendLine("- $dt | $typeLabel | $sign${formatNumber(tx.amount)} | $catLabel | $accLabel$notePart")
            }
        }

        return sb.toString().trimEnd()
    }

    private fun formatFrequency(frequency: Frequency, billingDay: Int, isRu: Boolean): String {
        return when (frequency) {
            Frequency.MONTHLY -> if (isRu) "ежемесячно ($billingDay числа)" else "monthly (day $billingDay)"
            Frequency.WEEKLY -> if (isRu) "еженедельно" else "weekly"
            Frequency.DAILY -> if (isRu) "ежедневно" else "daily"
        }
    }

    private fun formatCategory(category: String, isRu: Boolean): String {
        if (!isRu) {
            return when (category) {
                INTERNAL_CATEGORY_GOAL -> "Goal"
                INTERNAL_CATEGORY_BALANCE_ADJUSTMENT -> "Balance adjustment"
                INTERNAL_CATEGORY_INCOME, INTERNAL_CATEGORY_INCOME_TODAY -> "Top-up (today)"
                INTERNAL_CATEGORY_INCOME_DISTRIBUTED -> "Top-up (distributed)"
                else -> category
            }
        }
        return when (category) {
            "Food" -> "Еда"
            "Transport" -> "Транспорт"
            "Shopping" -> "Покупки"
            "Entertainment" -> "Развлечения"
            "Clothing" -> "Одежда"
            "Health" -> "Здоровье"
            "Bills" -> "Счета"
            "Subscriptions" -> "Подписки"
            "Other" -> "Другое"
            INTERNAL_CATEGORY_GOAL -> "Цель"
            INTERNAL_CATEGORY_BALANCE_ADJUSTMENT -> "Корректировка баланса"
            INTERNAL_CATEGORY_INCOME, INTERNAL_CATEGORY_INCOME_TODAY -> "Пополнение (на сегодня)"
            INTERNAL_CATEGORY_INCOME_DISTRIBUTED -> "Пополнение (по дням)"
            else -> category
        }
    }

    private fun formatNumber(value: Int): String = formatNumber(value.toLong())

    private fun formatNumber(value: Long): String {
        val negative = value < 0
        val digits = kotlin.math.abs(value).toString()
        val grouped = digits.reversed().chunked(3).joinToString(" ").reversed()
        return if (negative) "-$grouped" else grouped
    }
}
