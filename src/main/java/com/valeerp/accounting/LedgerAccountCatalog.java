package com.valeerp.accounting;

import com.valeerp.accounting.posting.PostingDefaults;
import com.valeerp.accounting.posting.PostingRole;
import com.valeerp.kernel.DomainException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Cuentas disponibles de una compañía: plan de cuentas, cuentas ya usadas en el
 * libro y cuentas configuradas para los asientos automáticos.
 */
@Service
@Transactional(readOnly = true)
public class LedgerAccountCatalog {

    private final ChartAccountRepository chartRepository;
    private final JournalEntryLineRepository lineRepository;
    private final LedgerProperties ledger;

    public LedgerAccountCatalog(ChartAccountRepository chartRepository,
                                JournalEntryLineRepository lineRepository,
                                LedgerProperties ledger) {
        this.chartRepository = chartRepository;
        this.lineRepository = lineRepository;
        this.ledger = ledger;
    }

    public List<LedgerAccount.Ref> list(Long companyId) {
        return List.copyOf(index(AccountingPolicy.requireCompany(companyId)).values());
    }

    public LedgerAccount require(Long companyId, String code) {
        AccountingPolicy.requireCompany(companyId);
        if (code == null || code.isBlank()) {
            throw new DomainException("La cuenta contable es obligatoria");
        }
        LedgerAccount.Ref ref = index(companyId).get(code.trim());
        if (ref == null) {
            throw new DomainException("La cuenta " + code + " no existe en el plan contable");
        }
        return LedgerAccount.of(ref.code(), ref.name(), ref.accountClass());
    }

    public Map<String, LedgerAccount.Ref> index(Long companyId) {
        Map<String, LedgerAccount.Ref> accounts = new TreeMap<>();
        for (ChartAccount account : chartRepository.findByCompanyIdOrderByCodeAsc(companyId)) {
            if (!account.isRetired() && account.isAllowsPosting()) {
                put(accounts, account.getCode(), account.getName(), account.getAccountClass());
            }
        }
        for (Object[] row : lineRepository.findUsedAccounts(companyId)) {
            put(accounts, (String) row[0], (String) row[1], (AccountClass) row[2]);
        }
        for (PostingRole role : PostingRole.values()) {
            LedgerAccount.Ref ref = PostingDefaults.of(ledger, role);
            put(accounts, ref.code(), ref.name(), ref.accountClass());
        }
        return accounts;
    }

    private static void put(Map<String, LedgerAccount.Ref> accounts, String code, String name, AccountClass type) {
        if (code == null || code.isBlank() || name == null || name.isBlank()) {
            return;
        }
        String trimmed = name.length() > LedgerAccount.NAME_MAX_LENGTH
                ? name.substring(0, LedgerAccount.NAME_MAX_LENGTH) : name;
        accounts.putIfAbsent(code.trim(), new LedgerAccount.Ref(code.trim(), trimmed, type));
    }
}
