package com.valeerp.accounting.costcenter;

import com.valeerp.accounting.AccountClass;
import com.valeerp.accounting.AccountingPolicy;
import com.valeerp.accounting.CostCenterAllocator;
import com.valeerp.accounting.JournalEntryLineDraft;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
public class RuleBasedCostCenterAllocator implements CostCenterAllocator {

    private final CostCenterRepository centerRepository;
    private final AllocationRuleRepository ruleRepository;

    public RuleBasedCostCenterAllocator(CostCenterRepository centerRepository,
                                        AllocationRuleRepository ruleRepository) {
        this.centerRepository = centerRepository;
        this.ruleRepository = ruleRepository;
    }

    @Override
    public List<JournalEntryLineDraft> allocate(Long companyId, String currency, List<JournalEntryLineDraft> lines) {
        Map<String, AllocationRule> rules = new HashMap<>();
        for (AllocationRule rule : ruleRepository.findByCompanyIdOrderByAccount_CodeAsc(companyId)) {
            rules.put(rule.getAccount().code(), rule);
        }
        List<JournalEntryLineDraft> result = new ArrayList<>();
        for (JournalEntryLineDraft line : lines) {
            if (line == null) {
                throw new DomainException("La línea del asiento es obligatoria");
            }
            if (line.costCenterId() != null) {
                requireCenter(companyId, line.costCenterId());
                result.add(line);
                continue;
            }
            AllocationRule rule = line.accountCode() == null ? null : rules.get(line.accountCode().trim());
            if (rule == null || !AccountingPolicy.isResult(AccountClass.require(line.accountClass()))) {
                result.add(line);
                continue;
            }
            result.addAll(split(rule, line, currency));
        }
        return result;
    }

    private void requireCenter(Long companyId, Long id) {
        CostCenter center = centerRepository.findById(id)
                .orElseThrow(() -> new DomainException("Centro de costo no encontrado"));
        if (!center.getCompanyId().equals(companyId)) {
            throw new DomainException("El centro de costo pertenece a otra compañía");
        }
    }

    private static List<JournalEntryLineDraft> split(AllocationRule rule, JournalEntryLineDraft line, String currency) {
        Money debit = Money.of(line.debit() == null ? BigDecimal.ZERO : line.debit(), currency);
        Money credit = Money.of(line.credit() == null ? BigDecimal.ZERO : line.credit(), currency);
        boolean isDebit = debit.isPositive() && credit.isZero();
        boolean isCredit = credit.isPositive() && debit.isZero();
        if (!isDebit && !isCredit) {
            return List.of(line);
        }
        List<Money> parts = rule.split(isDebit ? debit : credit);
        List<AllocationShare> shares = rule.getShares();
        List<JournalEntryLineDraft> split = new ArrayList<>();
        for (int i = 0; i < parts.size(); i++) {
            Money part = parts.get(i);
            if (!part.isPositive()) {
                continue;
            }
            split.add(new JournalEntryLineDraft(line.accountCode(), line.accountName(), line.accountClass(),
                    isDebit ? part.amount() : BigDecimal.ZERO,
                    isCredit ? part.amount() : BigDecimal.ZERO,
                    line.memo(), shares.get(i).costCenterId()));
        }
        return split;
    }
}
