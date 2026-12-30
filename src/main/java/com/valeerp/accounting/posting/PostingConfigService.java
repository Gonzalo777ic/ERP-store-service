package com.valeerp.accounting.posting;

import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.accounting.AccountClass;
import com.valeerp.accounting.AccountingPolicy;
import com.valeerp.accounting.LedgerAccount;
import com.valeerp.accounting.LedgerAccountCatalog;
import com.valeerp.accounting.LedgerProperties;
import com.valeerp.kernel.DomainException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
public class PostingConfigService {

    private final PostingAccountSettingRepository settingRepository;
    private final PostingToggleRepository toggleRepository;
    private final LedgerAccountCatalog catalog;
    private final LedgerProperties ledger;

    public PostingConfigService(PostingAccountSettingRepository settingRepository,
                                PostingToggleRepository toggleRepository,
                                LedgerAccountCatalog catalog,
                                LedgerProperties ledger) {
        this.settingRepository = settingRepository;
        this.toggleRepository = toggleRepository;
        this.catalog = catalog;
        this.ledger = ledger;
    }

    public Long companyOrDefault(Long companyId) {
        CompanyContext.ensureActive(companyId);
        return companyId == null ? CompanyContext.current() : companyId;
    }

    public boolean enabled(Long companyId, PostingKind kind) {
        return toggleRepository.findByCompanyIdAndKind(companyId, kind).map(PostingToggle::isEnabled).orElse(true);
    }

    public Map<PostingRole, LedgerAccount> accounts(Long companyId) {
        Map<PostingRole, LedgerAccount> accounts = new EnumMap<>(PostingRole.class);
        for (PostingRole role : PostingRole.values()) {
            LedgerAccount.Ref ref = PostingDefaults.of(ledger, role);
            if (ref.code() == null || ref.code().isBlank() || ref.name() == null || ref.name().isBlank()) {
                throw new DomainException("Configure la cuenta por defecto de " + role.label());
            }
            accounts.put(role, LedgerAccount.of(ref.code(), ref.name(), ref.accountClass()));
        }
        for (PostingAccountSetting setting : settingRepository.findByCompanyId(companyId)) {
            accounts.put(setting.getRole(), setting.getAccount());
        }
        return accounts;
    }

    public ConfigView view(Long companyId) {
        AccountingPolicy.requireCompany(companyId);
        Map<PostingRole, LedgerAccount> accounts = accounts(companyId);
        Map<PostingKind, Boolean> toggles = new EnumMap<>(PostingKind.class);
        toggleRepository.findByCompanyId(companyId).forEach(t -> toggles.put(t.getKind(), t.isEnabled()));
        return new ConfigView(
                Arrays.stream(PostingKind.values()).map(kind -> new KindView(kind, kind.label(),
                        toggles.getOrDefault(kind, true), kind.roles())).toList(),
                Arrays.stream(PostingRole.values()).map(role -> new AccountView(role, role.label(),
                        role.accountClass(), accounts.get(role).ref())).toList());
    }

    @Transactional
    public ConfigView update(Long companyId, ConfigRequest request) {
        AccountingPolicy.requireCompany(companyId);
        Map<String, LedgerAccount.Ref> available = catalog.index(companyId);
        Map<PostingRole, PostingAccountSetting> settings = new EnumMap<>(PostingRole.class);
        settingRepository.findByCompanyId(companyId).forEach(s -> settings.put(s.getRole(), s));
        for (AccountChange change : request.accounts() == null ? List.<AccountChange>of() : request.accounts()) {
            if (change.role() == null || change.accountCode() == null) {
                throw new DomainException("Cada asignación exige rol y cuenta");
            }
            LedgerAccount.Ref ref = available.get(change.accountCode().trim());
            if (ref == null) {
                throw new DomainException("Cuenta contable no encontrada: " + change.accountCode());
            }
            LedgerAccount account = LedgerAccount.of(ref.code(), ref.name(), ref.accountClass());
            PostingAccountSetting setting = settings.get(change.role());
            if (setting == null) {
                setting = PostingAccountSetting.of(companyId, change.role(), account);
                settings.put(change.role(), setting);
            } else {
                setting.assign(account);
            }
            settingRepository.save(setting);
        }
        for (KindChange change : request.kinds() == null ? List.<KindChange>of() : request.kinds()) {
            if (change.kind() == null) {
                throw new DomainException("La operación es obligatoria");
            }
            PostingToggle toggle = toggleRepository.findByCompanyIdAndKind(companyId, change.kind())
                    .orElseGet(() -> PostingToggle.of(companyId, change.kind(), change.enabled()));
            toggle.switchTo(change.enabled());
            toggleRepository.save(toggle);
        }
        settingRepository.flush();
        toggleRepository.flush();
        return view(companyId);
    }

    public record ConfigView(List<KindView> kinds, List<AccountView> accounts) {
    }

    public record KindView(PostingKind kind, String label, boolean enabled, List<PostingRole> roles) {
    }

    public record AccountView(PostingRole role, String label, AccountClass accountClass,
                              LedgerAccount.Ref account) {
    }

    public record ConfigRequest(List<KindChange> kinds, List<AccountChange> accounts) {
    }

    public record KindChange(PostingKind kind, boolean enabled) {
    }

    public record AccountChange(PostingRole role, String accountCode) {
    }
}
