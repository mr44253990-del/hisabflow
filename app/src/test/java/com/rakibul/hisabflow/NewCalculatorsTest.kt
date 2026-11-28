package com.rakibul.hisabflow

import com.rakibul.hisabflow.util.Calculators
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NewCalculatorsTest {

    // Zakat: 2.5% of wealth above nisab.

    @Test
    fun `zakat due is 2_5 percent above nisab`() {
        val wealth = Calculators.zakatableWealth(50_000_00L, 30_000_00L, 0L, 20_000_00L)
        assertEquals(100_000_00L, wealth)
        assertEquals(2_500_00L, Calculators.zakatDue(wealth, 80_000_00L))
    }

    @Test
    fun `zakat is zero below nisab`() {
        assertEquals(0L, Calculators.zakatDue(50_000_00L, 80_000_00L))
        assertEquals(0L, Calculators.zakatDue(0L, 80_000_00L))
    }

    @Test
    fun `zakat breakdown sums all wealth kinds`() {
        assertEquals(
            10_000_00L,
            Calculators.zakatableWealth(4_000_00L, 3_000_00L, 2_000_00L, 1_000_00L)
        )
    }

    // Salary breakdown: basic 60%, house rent 50% of basic, medical 10%,
    // conveyance 5% of basic; tax estimate from the 350,000 annual threshold.

    @Test
    fun `salary breakdown splits gross correctly`() {
        val b = Calculators.salaryBreakdown(100_000_00L)
        assertEquals(100_000_00L, b.grossMinor)
        assertEquals(60_000_00L, b.basicMinor)
        assertEquals(30_000_00L, b.houseRentMinor)
        assertEquals(6_000_00L, b.medicalMinor)
        assertEquals(3_000_00L, b.conveyanceMinor)
        assertEquals(1_000_00L, b.otherAllowancesMinor)
        // Annual 1,200,000: taxable 850,000 -> 10,000 + 112,500 = 122,500/yr.
        assertEquals(1_020_833L, b.taxMinor)
        assertEquals(100_000_00L - 1_020_833L, b.netMinor)
    }

    @Test
    fun `salary below tax threshold has no tax`() {
        val b = Calculators.salaryBreakdown(20_000_00L)
        assertEquals(0L, b.taxMinor)
        assertEquals(20_000_00L, b.netMinor)
        assertEquals(12_000_00L, b.basicMinor)
    }

    @Test
    fun `salary zero gross is all zero`() {
        val b = Calculators.salaryBreakdown(0L)
        assertEquals(0L, b.netMinor)
        assertEquals(0L, b.taxMinor)
    }

    @Test
    fun `annual tax estimate uses 350k threshold`() {
        assertEquals(0L, Calculators.annualTaxEstimate(350_000_00L))
        assertEquals(0L, Calculators.annualTaxEstimate(200_000_00L))
        // 450,000: 100,000 taxable at 10% = 10,000.
        assertEquals(10_000_00L, Calculators.annualTaxEstimate(450_000_00L))
    }

    // Compound interest: maturity = P * (1 + r/n)^(n*t).

    @Test
    fun `compound interest yearly matches simple growth for one year`() {
        val r = Calculators.compoundInterest(10_000_00L, 10.0, 1, 1)
        assertEquals(11_000_00L, r.maturityMinor)
        assertEquals(1_000_00L, r.interestMinor)
        assertEquals(listOf(11_000_00L), r.yearlyBalancesMinor)
    }

    @Test
    fun `compound interest grows each year`() {
        val r = Calculators.compoundInterest(10_000_00L, 10.0, 3, 1)
        assertEquals(3, r.yearlyBalancesMinor.size)
        assertEquals(11_000_00L, r.yearlyBalancesMinor[0])
        assertEquals(12_100_00L, r.yearlyBalancesMinor[1])
        assertEquals(13_310_00L, r.yearlyBalancesMinor[2])
        assertEquals(13_310_00L, r.maturityMinor)
        assertEquals(3_310_00L, r.interestMinor)
    }

    @Test
    fun `monthly compounding beats yearly compounding`() {
        val yearly = Calculators.compoundInterest(10_000_00L, 12.0, 1, 1)
        val monthly = Calculators.compoundInterest(10_000_00L, 12.0, 1, 12)
        assertTrue(monthly.maturityMinor > yearly.maturityMinor)
        assertEquals(11_200_00L, yearly.maturityMinor)
    }

    @Test
    fun `compound interest with zero rate returns principal`() {
        val r = Calculators.compoundInterest(10_000_00L, 0.0, 5, 12)
        assertEquals(10_000_00L, r.maturityMinor)
        assertEquals(0L, r.interestMinor)
    }
}
