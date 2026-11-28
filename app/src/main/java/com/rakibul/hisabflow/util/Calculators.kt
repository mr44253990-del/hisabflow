package com.rakibul.hisabflow.util

import com.rakibul.hisabflow.domain.FinanceCalculator
import java.util.Calendar
import kotlin.math.ceil
import kotlin.math.pow
import kotlin.math.roundToLong

/**
 * Pure calculator functions for the Tools screens.
 *
 * Money is always Long minor units; [FinanceCalculator] does every money
 * total. Double is used ONLY for rate/percentage display math, never for
 * stored money.
 */
object Calculators {

    /** Sum of a list of amounts (expense / income calculator). */
    fun sumAmounts(amounts: List<Long>): Long = FinanceCalculator.totalBalance(amounts)

    /** X percent of Y (both money, result in minor units). */
    fun percentOf(percent: Double, amountMinor: Long): Long =
        ((amountMinor.toDouble() * percent) / 100.0).roundToLong()

    /** X is what percent of Y — Double percentage for display only. */
    fun whatPercent(partMinor: Long, wholeMinor: Long): Double {
        if (wholeMinor <= 0) return 0.0
        return partMinor.toDouble() / wholeMinor.toDouble() * 100.0
    }

    /** Split a bill: total + tip% shared by [people]. Returns per-person minor units. */
    fun splitBill(totalMinor: Long, people: Int, tipPercent: Double): Long {
        if (people <= 0) return 0L
        val tip = percentOf(tipPercent, totalMinor)
        val grandTotal = FinanceCalculator.netSavings(
            FinanceCalculator.totalBalance(listOf(totalMinor, tip)), 0L
        )
        return (grandTotal.toDouble() / people).roundToLong()
    }

    /** Tip amount for a split bill, in minor units. */
    fun tipAmount(totalMinor: Long, tipPercent: Double): Long = percentOf(tipPercent, totalMinor)

    /** Monthly saving x months -> total saved. */
    fun savingsTotal(monthlyMinor: Long, months: Int): Long {
        if (months <= 0 || monthlyMinor <= 0) return 0L
        return monthlyMinor * months.toLong()
    }

    /** Months needed to reach [targetMinor] saving [monthlyMinor] per month (ceil). */
    fun monthsToReachTarget(targetMinor: Long, monthlyMinor: Long): Int {
        if (monthlyMinor <= 0 || targetMinor <= 0) return 0
        return ceil(targetMinor.toDouble() / monthlyMinor.toDouble()).toInt()
    }

    /** Estimated date (epoch millis) after [months] months from [fromEpochMillis]. */
    fun dateAfterMonths(fromEpochMillis: Long, months: Int): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = fromEpochMillis }
        cal.add(Calendar.MONTH, months)
        return cal.timeInMillis
    }

    /** Days left in the current month, including today. */
    fun daysLeftInMonth(nowEpochMillis: Long): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = nowEpochMillis }
        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        return (maxDay - cal.get(Calendar.DAY_OF_MONTH) + 1).coerceAtLeast(1)
    }

    /** Per-day allowance: remaining budget / days left. */
    fun dailyAllowance(remainingMinor: Long, daysLeft: Int): Long {
        if (daysLeft <= 0) return 0L
        return (remainingMinor.toDouble() / daysLeft).roundToLong()
    }

    /** Monthly budget remaining: income - planned expenses. */
    fun monthlyBudgetRemaining(incomeMinor: Long, plannedExpenses: List<Long>): Long =
        FinanceCalculator.netSavings(incomeMinor, FinanceCalculator.totalBalance(plannedExpenses))

    /**
     * EMI for a loan. [annualRatePercent] e.g. 12.0 = 12% per year.
     * Double is used only for the rate formula; the returned EMI is rounded
     * to minor units and all totals use FinanceCalculator.
     */
    fun emi(principalMinor: Long, annualRatePercent: Double, months: Int): Long {
        if (principalMinor <= 0 || months <= 0) return 0L
        if (annualRatePercent <= 0.0) return (principalMinor.toDouble() / months).roundToLong()
        val r = annualRatePercent / 1200.0
        val factor = (1.0 + r).pow(months.toDouble())
        val emiDouble = principalMinor.toDouble() * r * factor / (factor - 1.0)
        return emiDouble.roundToLong()
    }

    /** Total amount paid over the loan term (EMI x months). */
    fun loanTotalPaid(emiMinor: Long, months: Int): Long =
        if (months <= 0) 0L else emiMinor * months.toLong()

    /** Total interest paid: total paid - principal. */
    fun loanTotalInterest(totalPaidMinor: Long, principalMinor: Long): Long =
        FinanceCalculator.netSavings(totalPaidMinor, principalMinor)

    /** Profit (positive) or loss (negative) in minor units. */
    fun profitOrLoss(costMinor: Long, sellingMinor: Long): Long =
        FinanceCalculator.netSavings(sellingMinor, costMinor)

    /** Profit/loss as a percentage of cost — Double for display only. */
    fun profitOrLossPercent(costMinor: Long, sellingMinor: Long): Double {
        if (costMinor <= 0) return 0.0
        return (sellingMinor - costMinor).toDouble() / costMinor.toDouble() * 100.0
    }

    /** Whole days between two epoch-millis dates (absolute value). */
    fun daysBetween(startEpochMillis: Long, endEpochMillis: Long): Long {
        val diff = kotlin.math.abs(endEpochMillis - startEpochMillis)
        return diff / 86_400_000L
    }

    /**
     * Static, last-known currency rates (BDT per 1 unit of the currency).
     * These are OFFLINE fallback rates only — never presented as live.
     */
    val STATIC_RATES_BDT_PER_UNIT: Map<String, Double> = mapOf(
        "BDT" to 1.0,
        "USD" to 121.0,
        "EUR" to 131.0,
        "INR" to 1.38
    )

    /** Convert [amountMinor] in [fromCode] to minor units of [toCode] via the static BDT pivot. */
    fun convertCurrency(amountMinor: Long, fromCode: String, toCode: String): Long {
        val fromRate = STATIC_RATES_BDT_PER_UNIT[fromCode] ?: return 0L
        val toRate = STATIC_RATES_BDT_PER_UNIT[toCode] ?: return 0L
        if (toRate == 0.0) return 0L
        val inBdt = amountMinor.toDouble() * fromRate
        return (inBdt / toRate).roundToLong()
    }

    // ------------------------------------------------------------------
    // Zakat calculator (v1.3). Zakat is 2.5% of zakatable wealth held for a
    // lunar year, due only when the total reaches the nisab threshold.
    // All wealth inputs and the nisab are money in minor units.
    // ------------------------------------------------------------------

    /** Total zakatable wealth: cash + gold + silver + business assets. */
    fun zakatableWealth(
        cashMinor: Long,
        goldMinor: Long,
        silverMinor: Long,
        businessMinor: Long
    ): Long = FinanceCalculator.totalBalance(
        listOf(cashMinor, goldMinor, silverMinor, businessMinor)
    )

    /**
     * Zakat due in minor units: 2.5% of [zakatableMinor] when it reaches
     * [nisabMinor], otherwise 0 (below nisab, no zakat is due).
     */
    fun zakatDue(zakatableMinor: Long, nisabMinor: Long): Long {
        if (zakatableMinor < nisabMinor || zakatableMinor <= 0L) return 0L
        return ((zakatableMinor.toDouble() * 2.5) / 100.0).roundToLong()
    }

    // ------------------------------------------------------------------
    // Salary breakdown calculator (v1.3). Splits a monthly gross salary
    // into the common Bangladeshi pay structure and estimates income tax.
    // The split is a standard structure, not the user's payslip — the
    // screen says so. Money in minor units; percentages are Doubles for
    // display math only.
    // ------------------------------------------------------------------

    data class SalaryBreakdown(
        val grossMinor: Long,
        val basicMinor: Long,
        val houseRentMinor: Long,
        val medicalMinor: Long,
        val conveyanceMinor: Long,
        val otherAllowancesMinor: Long,
        val taxMinor: Long,
        val netMinor: Long
    )

    /**
     * Bangladesh individual tax-free threshold (annual, 2024-25): 350,000 BDT.
     * Used only for the rough monthly tax estimate below.
     */
    const val BD_TAX_FREE_ANNUAL_MINOR: Long = 350_000_00L

    /**
     * Rough annual income-tax estimate for a salaried individual (minor units).
     * 10% on the first 100,000 BDT above the tax-free threshold, 15% above
     * that. This is an estimate for planning only — real tax depends on the
     * current NBR slabs, rebates and the user's full income.
     */
    fun annualTaxEstimate(annualGrossMinor: Long): Long {
        val taxable = annualGrossMinor - BD_TAX_FREE_ANNUAL_MINOR
        if (taxable <= 0L) return 0L
        val firstSlab = minOf(taxable, 100_000_00L)
        val rest = taxable - firstSlab
        return ((firstSlab.toDouble() * 0.10) + (rest.toDouble() * 0.15)).roundToLong()
    }

    /** Breaks a monthly gross salary into basic / allowances / tax / net. */
    fun salaryBreakdown(grossMinor: Long): SalaryBreakdown {
        if (grossMinor <= 0L) {
            return SalaryBreakdown(0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L)
        }
        val basic = ((grossMinor.toDouble() * 0.60)).roundToLong()
        val houseRent = ((basic.toDouble() * 0.50)).roundToLong()
        val medical = ((basic.toDouble() * 0.10)).roundToLong()
        val conveyance = ((basic.toDouble() * 0.05)).roundToLong()
        val other = (grossMinor - basic - houseRent - medical - conveyance).coerceAtLeast(0L)
        val annualTax = annualTaxEstimate(grossMinor * 12L)
        val monthlyTax = (annualTax.toDouble() / 12.0).roundToLong()
        val net = (grossMinor - monthlyTax).coerceAtLeast(0L)
        return SalaryBreakdown(
            grossMinor = grossMinor,
            basicMinor = basic,
            houseRentMinor = houseRent,
            medicalMinor = medical,
            conveyanceMinor = conveyance,
            otherAllowancesMinor = other,
            taxMinor = monthlyTax,
            netMinor = net
        )
    }

    // ------------------------------------------------------------------
    // Compound interest calculator (v1.3).
    // ------------------------------------------------------------------

    data class CompoundResult(
        val principalMinor: Long,
        val maturityMinor: Long,
        val interestMinor: Long,
        /** Balance at the end of each year, in minor units (chart data). */
        val yearlyBalancesMinor: List<Long>
    )

    /**
     * Compound growth: maturity = P * (1 + r/n)^(n*t).
     * [annualRatePercent] e.g. 10.0 = 10% per year, [compoundsPerYear] e.g.
     * 12 = monthly compounding. [yearlyBalancesMinor] holds the balance
     * at the end of each year for the growth chart/table.
     */
    fun compoundInterest(
        principalMinor: Long,
        annualRatePercent: Double,
        years: Int,
        compoundsPerYear: Int
    ): CompoundResult {
        if (principalMinor <= 0L || years <= 0 || compoundsPerYear <= 0) {
            return CompoundResult(principalMinor, principalMinor, 0L, emptyList())
        }
        val r = annualRatePercent / 100.0
        val n = compoundsPerYear.toDouble()
        val maturity = if (r <= 0.0) {
            principalMinor.toDouble()
        } else {
            principalMinor.toDouble() * (1.0 + r / n).pow(n * years)
        }.roundToLong()
        val yearly = (1..years).map { year ->
            val balance = if (r <= 0.0) {
                principalMinor.toDouble()
            } else {
                principalMinor.toDouble() * (1.0 + r / n).pow(n * year)
            }.roundToLong()
            balance
        }
        return CompoundResult(
            principalMinor = principalMinor,
            maturityMinor = maturity,
            interestMinor = (maturity - principalMinor).coerceAtLeast(0L),
            yearlyBalancesMinor = yearly
        )
    }
}
