package com.valeerp.accounting.asset;

import com.valeerp.kernel.DomainEntity;
import jakarta.persistence.EntityListeners;
import com.valeerp.kernel.company.CompanyGuard;
import com.valeerp.kernel.company.CompanyOwned;
import org.hibernate.annotations.Filter;
import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.accounting.AccountClass;
import com.valeerp.accounting.AccountingPolicy;
import com.valeerp.accounting.LedgerAccount;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Activo fijo con depreciación lineal mensual. */
@Entity
@EntityListeners(CompanyGuard.class)
@Filter(name = CompanyContext.FILTER)
@Table(name = "accounting_fixed_assets")
public class FixedAsset extends DomainEntity implements CompanyOwned {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    private long version;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(nullable = false, length = AccountingPolicy.CODE_MAX_LENGTH)
    private String code;

    @Column(nullable = false, length = AccountingPolicy.NAME_MAX_LENGTH)
    private String name;

    @Column(name = "acquisition_date", nullable = false)
    private LocalDate acquisitionDate;

    @Column(name = "depreciation_start", nullable = false)
    private LocalDate depreciationStart;

    @Column(nullable = false, precision = 19, scale = Money.SCALE)
    private BigDecimal cost;

    @Column(name = "residual_value", nullable = false, precision = 19, scale = Money.SCALE)
    private BigDecimal residualValue;

    @Column(name = "useful_life_months", nullable = false)
    private int usefulLifeMonths;

    @Column(name = "accumulated_depreciation", nullable = false, precision = 19, scale = Money.SCALE)
    private BigDecimal accumulatedDepreciation;

    @Column(name = "cost_center_id")
    private Long costCenterId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private FixedAssetStatus status;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "code", column = @Column(name = "asset_account_code", nullable = false, length = 32)),
            @AttributeOverride(name = "name", column = @Column(name = "asset_account_name", nullable = false, length = 160)),
            @AttributeOverride(name = "accountClass", column = @Column(name = "asset_account_class", nullable = false, length = 32))
    })
    private LedgerAccount assetAccount;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "code", column = @Column(name = "accumulated_account_code", nullable = false, length = 32)),
            @AttributeOverride(name = "name", column = @Column(name = "accumulated_account_name", nullable = false, length = 160)),
            @AttributeOverride(name = "accountClass", column = @Column(name = "accumulated_account_class", nullable = false, length = 32))
    })
    private LedgerAccount accumulatedAccount;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "code", column = @Column(name = "expense_account_code", nullable = false, length = 32)),
            @AttributeOverride(name = "name", column = @Column(name = "expense_account_name", nullable = false, length = 160)),
            @AttributeOverride(name = "accountClass", column = @Column(name = "expense_account_class", nullable = false, length = 32))
    })
    private LedgerAccount expenseAccount;

    @OneToMany(mappedBy = "asset", cascade = CascadeType.ALL)
    @OrderBy("chargeDate asc")
    private List<DepreciationCharge> charges = new ArrayList<>();

    protected FixedAsset() {
    }

    public static FixedAsset register(Long companyId, String code, String name, LocalDate acquisitionDate,
                                      LocalDate depreciationStart, Money cost, Money residual, int lifeMonths,
                                      LedgerAccount assetAccount, LedgerAccount accumulatedAccount,
                                      LedgerAccount expenseAccount, Long costCenterId) {
        FixedAsset asset = new FixedAsset();
        asset.companyId = AccountingPolicy.requireCompany(companyId);
        asset.code = AccountingPolicy.requireCode(code, "El código del activo");
        asset.name = AccountingPolicy.requireText(name, AccountingPolicy.NAME_MAX_LENGTH, "El nombre del activo");
        asset.acquisitionDate = AccountingPolicy.requireDate(acquisitionDate, "La fecha de adquisición");
        LocalDate start = depreciationStart == null ? acquisitionDate : depreciationStart;
        if (YearMonth.from(start).isBefore(YearMonth.from(acquisitionDate))) {
            throw new DomainException("La depreciación no puede iniciar antes de la adquisición");
        }
        asset.depreciationStart = start.withDayOfMonth(1);
        if (cost == null || !cost.isPositive()) {
            throw new DomainException("El costo del activo debe ser mayor que cero");
        }
        Money salvage = residual == null ? AccountingPolicy.zero() : residual;
        if (salvage.isNegative() || !salvage.lessThan(cost)) {
            throw new DomainException("El valor residual debe ser menor que el costo");
        }
        if (lifeMonths <= 0 || lifeMonths > AccountingPolicy.MAX_USEFUL_LIFE_MONTHS) {
            throw new DomainException("La vida útil debe estar entre 1 y "
                    + AccountingPolicy.MAX_USEFUL_LIFE_MONTHS + " meses");
        }
        asset.cost = cost.amount();
        asset.residualValue = salvage.amount();
        asset.usefulLifeMonths = lifeMonths;
        asset.accumulatedDepreciation = AccountingPolicy.zero().amount();
        asset.assetAccount = assetAccount.requireClass(AccountClass.ASSET, "La cuenta del activo");
        asset.accumulatedAccount = accumulatedAccount.requireClass(AccountClass.ASSET,
                "La cuenta de depreciación acumulada");
        asset.expenseAccount = expenseAccount.requireClass(AccountClass.EXPENSE, "La cuenta de gasto");
        if (assetAccount.code().equals(accumulatedAccount.code())) {
            throw new DomainException("La depreciación acumulada requiere una cuenta distinta a la del activo");
        }
        if (!asset.monthlyDepreciation().isPositive()) {
            throw new DomainException("La depreciación mensual resultante es cero");
        }
        asset.costCenterId = costCenterId;
        asset.status = FixedAssetStatus.ACTIVE;
        return asset;
    }

    public Money depreciable() {
        return cost().minus(residual());
    }

    public Money monthlyDepreciation() {
        return AccountingPolicy.money(depreciable().amount()
                .divide(BigDecimal.valueOf(usefulLifeMonths), Money.SCALE, Money.ROUNDING));
    }

    /** Mes del próximo cargo; nulo si el activo ya no se deprecia. */
    public YearMonth nextMonth() {
        if (status != FixedAssetStatus.ACTIVE) {
            return null;
        }
        return YearMonth.from(depreciationStart).plusMonths(charges.size());
    }

    /** Importe del próximo cargo. El último mes absorbe el redondeo. */
    public Money nextCharge() {
        Money remaining = depreciable().minus(accumulated());
        if (charges.size() + 1 >= usefulLifeMonths) {
            return remaining;
        }
        return monthlyDepreciation().cappedAt(remaining);
    }

    public void recordCharge(YearMonth month, Money amount, Long journalEntryId) {
        if (!month.equals(nextMonth())) {
            throw new DomainException("El cargo no corresponde al siguiente mes de depreciación");
        }
        if (journalEntryId == null || !amount.equals(nextCharge())) {
            throw new DomainException("El cargo de depreciación no coincide con el cálculo del activo");
        }
        charges.add(DepreciationCharge.of(this, month.atEndOfMonth(), amount, journalEntryId));
        accumulatedDepreciation = accumulated().plus(amount).amount();
        if (charges.size() >= usefulLifeMonths || !depreciable().greaterThan(accumulated())) {
            status = FixedAssetStatus.FULLY_DEPRECIATED;
        }
    }

    public void dispose() {
        if (status == FixedAssetStatus.DISPOSED) {
            throw new DomainException("El activo ya fue dado de baja");
        }
        status = FixedAssetStatus.DISPOSED;
    }

    public Money cost() {
        return AccountingPolicy.money(cost);
    }

    public Money residual() {
        return AccountingPolicy.money(residualValue);
    }

    public Money accumulated() {
        return AccountingPolicy.money(accumulatedDepreciation);
    }

    public Money bookValue() {
        return cost().minus(accumulated());
    }

    public Long getId() {
        return id;
    }

    public Long getCompanyId() {
        return companyId;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public LocalDate getAcquisitionDate() {
        return acquisitionDate;
    }

    public LocalDate getDepreciationStart() {
        return depreciationStart;
    }

    public int getUsefulLifeMonths() {
        return usefulLifeMonths;
    }

    public Long getCostCenterId() {
        return costCenterId;
    }

    public FixedAssetStatus getStatus() {
        return status;
    }

    public LedgerAccount getAssetAccount() {
        return assetAccount;
    }

    public LedgerAccount getAccumulatedAccount() {
        return accumulatedAccount;
    }

    public LedgerAccount getExpenseAccount() {
        return expenseAccount;
    }

    public List<DepreciationCharge> getCharges() {
        return List.copyOf(charges);
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof FixedAsset asset && id != null && id.equals(asset.id));
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }
}
