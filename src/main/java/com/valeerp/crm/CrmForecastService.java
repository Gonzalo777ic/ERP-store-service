package com.valeerp.crm;

import com.valeerp.kernel.Money;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/** Pronóstico ponderado de las oportunidades abiertas de un pipeline. */
@Service
public class CrmForecastService {

    private final CrmPipelineService pipelineService;
    private final CrmOpportunityRepository opportunityRepository;

    public CrmForecastService(CrmPipelineService pipelineService, CrmOpportunityRepository opportunityRepository) {
        this.pipelineService = pipelineService;
        this.opportunityRepository = opportunityRepository;
    }

    @Transactional(readOnly = true)
    public ForecastResponse forecast(Long pipelineId) {
        CrmPipeline pipeline = pipelineService.require(pipelineId);
        Map<Long, List<CrmOpportunity>> byStage = opportunityRepository
                .findByPipelineIdAndStatusOrderByCreatedAtAsc(pipelineId, OpportunityStatus.OPEN)
                .stream()
                .collect(Collectors.groupingBy(CrmOpportunity::getStageId));

        List<ForecastResponse.StageLine> lines = new ArrayList<>();
        Map<String, Accumulator> totals = new TreeMap<>();
        for (CrmPipelineStage stage : pipeline.activeStages()) {
            List<CrmOpportunity> opportunities = byStage.getOrDefault(stage.getId(), List.of());
            if (stage.getOutcome().isTerminal() && opportunities.isEmpty()) {
                continue;
            }
            Map<String, Accumulator> perCurrency = new LinkedHashMap<>();
            BigDecimal factor = CrmPolicy.probabilityFactor(stage.getProbability());
            for (CrmOpportunity opportunity : opportunities) {
                Money expected = opportunity.expectedRevenue();
                Money weighted = expected.times(factor);
                perCurrency.computeIfAbsent(expected.currency(), Accumulator::new).add(expected, weighted);
                totals.computeIfAbsent(expected.currency(), Accumulator::new).add(expected, weighted);
            }
            if (perCurrency.isEmpty()) {
                String currency = CrmPolicy.DEFAULT_CURRENCY.code();
                perCurrency.put(currency, new Accumulator(currency));
            }
            perCurrency.forEach((currency, acc) -> lines.add(new ForecastResponse.StageLine(
                    stage.getId(),
                    stage.getName(),
                    stage.getProbability(),
                    currency,
                    acc.count,
                    acc.expected.amount(),
                    acc.weighted.amount()
            )));
        }

        List<ForecastResponse.Total> totalLines = totals.entrySet().stream()
                .map(entry -> new ForecastResponse.Total(
                        entry.getKey(),
                        entry.getValue().count,
                        entry.getValue().expected.amount(),
                        entry.getValue().weighted.amount()
                ))
                .toList();
        return new ForecastResponse(pipeline.getId(), pipeline.getName(), lines, totalLines);
    }

    private static final class Accumulator {
        private int count;
        private Money expected;
        private Money weighted;

        private Accumulator(String currency) {
            this.expected = Money.zero(currency);
            this.weighted = Money.zero(currency);
        }

        private void add(Money expectedAmount, Money weightedAmount) {
            count++;
            expected = expected.plus(expectedAmount);
            weighted = weighted.plus(weightedAmount);
        }
    }
}
