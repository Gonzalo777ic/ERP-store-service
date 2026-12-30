package com.valeerp.sales;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class PenaltyPolicy {

    private static BigDecimal monthlyRate = new BigDecimal("0.009");

    public PenaltyPolicy(@Value("${valeerp.collections.monthly-penalty-rate}") BigDecimal monthlyRate) {
        PenaltyPolicy.monthlyRate = monthlyRate;
    }

    public static BigDecimal monthlyRate() {
        return monthlyRate;
    }
}
