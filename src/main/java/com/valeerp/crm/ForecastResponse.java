package com.valeerp.crm;

import java.math.BigDecimal;
import java.util.List;

public record ForecastResponse(
        Long pipelineId,
        String pipelineName,
        List<StageLine> stages,
        List<Total> totals
) {

    public record StageLine(
            Long stageId,
            String stageName,
            int probability,
            String currency,
            int opportunityCount,
            BigDecimal expectedAmount,
            BigDecimal weightedAmount
    ) {
    }

    public record Total(
            String currency,
            int opportunityCount,
            BigDecimal expectedAmount,
            BigDecimal weightedAmount
    ) {
    }
}
