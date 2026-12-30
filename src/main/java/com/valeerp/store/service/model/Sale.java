package com.valeerp.store.service.model;

import com.valeerp.kernel.company.CompanyOwnedRecord;
import org.hibernate.annotations.Filter;
import com.valeerp.kernel.company.CompanyContext;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.OptimisticVersion;
import com.valeerp.sales.PricedLine;
import com.valeerp.sales.RegisterSale;
import com.valeerp.sales.SaleTotals;
import lombok.Getter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Filter(name = CompanyContext.FILTER)
@Table(name = "sales")
@Getter
public class Sale extends CompanyOwnedRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    @Column(name = OptimisticVersion.COLUMN, nullable = false, columnDefinition = OptimisticVersion.DEFINITION)
    private long version;

    @Column(name = "client_id")
    private Long clientId;

    @Column(name = "seller_id", nullable = false)
    private Long sellerId;

    @Column(name = "sale_date", nullable = false)
    private LocalDateTime saleDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 50)
    private SaleTypeEnum type;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_condition", nullable = false, length = 50)
    private PaymentConditionEnum paymentCondition;

    @Column(name = "status", nullable = false, length = 50)
    @Enumerated(EnumType.STRING)
    private SaleStatus status;

    @Column(name = "total_amount", nullable = false)
    private java.math.BigDecimal totalAmount;

    @Column(name = "total_discount", nullable = false)
    private java.math.BigDecimal totalDiscount;

    @Column(name = "global_discount", nullable = false)
    private java.math.BigDecimal globalDiscount = java.math.BigDecimal.ZERO;

    @Column(name = "tax_amount", nullable = false)
    private java.math.BigDecimal taxAmount = java.math.BigDecimal.ZERO;

    @Column(name = "base_amount", nullable = false)
    private java.math.BigDecimal baseAmount = java.math.BigDecimal.ZERO;

    @Column(name = "sales_team_id")
    private Long salesTeamId;

    @Column(name = "territory_id")
    private Long territoryId;

    @Column(name = "commission_rule_id")
    private Long commissionRuleId;

    @OneToMany(mappedBy = "sale", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @JsonIgnoreProperties("sale")
    private List<SaleDetail> details = new ArrayList<>();

    @OneToOne(mappedBy = "sale", cascade = CascadeType.ALL, fetch = FetchType.EAGER)
    @JsonIgnoreProperties("sale")
    private AccountsReceivable accountsReceivable;

    @Column(name = "due_date", nullable = false)
    private LocalDateTime dueDate;

    @Column(name = "credit_days")
    private Integer creditDays;


    @OneToMany(mappedBy = "sale", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @JsonIgnoreProperties("sale")
    private List<SalesDocument> documents = new ArrayList<>();

    @OneToMany(mappedBy = "sale", fetch = FetchType.LAZY)


    @JsonIgnoreProperties({"sale", "hibernateLazyInitializer", "handler"})
    private List<SaleReturn> returns = new ArrayList<>();


    protected Sale() {
    }

    public static Sale issue(RegisterSale request, SaleTypeEnum type, PaymentConditionEnum condition,
                             SaleTotals totals, LocalDateTime dueDate) {
        Sale sale = new Sale();
        sale.clientId = request.clientId();
        sale.sellerId = request.sellerId();
        sale.saleDate = request.saleDate();
        sale.type = type;
        sale.paymentCondition = condition;
        sale.status = SaleStatus.EMITIDA;
        sale.totalAmount = totals.net().amount();
        sale.totalDiscount = totals.totalDiscount().amount();
        sale.globalDiscount = totals.globalDiscount().amount();
        sale.taxAmount = totals.tax().amount();
        sale.baseAmount = totals.base().amount();
        sale.salesTeamId = request.salesTeamId();
        sale.territoryId = request.territoryId();
        sale.commissionRuleId = request.commissionRuleId();
        sale.dueDate = dueDate;
        sale.creditDays = request.creditDays();
        return sale;
    }

    public SaleDetail addDetail(RegisterSale.Line line, PricedLine priced) {
        if (status == SaleStatus.CANCELADA) {
            throw new DomainException("No se pueden agregar líneas a una venta cancelada");
        }
        SaleDetail detail = SaleDetail.of(this, line, priced);
        details.add(detail);
        return detail;
    }

    public void attachReceivable(AccountsReceivable receivable) {
        if (accountsReceivable != null) {
            throw new DomainException("La venta ya tiene una cuenta por cobrar");
        }
        this.accountsReceivable = receivable;
    }

    public void cancel() {
        if (status == SaleStatus.CANCELADA) {
            throw new DomainException("La venta ya está cancelada");
        }
        status = SaleStatus.CANCELADA;
    }

    public java.math.BigDecimal getPaidAmount() {
        return accountsReceivable != null
                ? accountsReceivable.getPaidAmount()
                : java.math.BigDecimal.ZERO;
    }

    public java.math.BigDecimal getBalance() {
        if (accountsReceivable != null) {
            return accountsReceivable.getBalance();
        }
        return totalAmount != null ? totalAmount : java.math.BigDecimal.ZERO;
    }

    public String getPaymentStatus() {
        if (accountsReceivable == null) return "PENDIENTE";
        return accountsReceivable.getStatus().name();
    }

    public boolean isOverdue() {
        if (accountsReceivable == null) return false;
        LocalDate today = LocalDate.now();

        if (accountsReceivable.getInstallments() == null) return false;

        return accountsReceivable.getInstallments().stream()
                .anyMatch(i -> i.isOverdue(today));
    }

    public boolean hasFiscalDocument() {
        if (documents == null || documents.isEmpty()) return false;
        return documents.stream()
                .anyMatch(d -> d.getStatus() != SalesDocumentStatus.VOIDED &&
                        d.getStatus() != SalesDocumentStatus.REJECTED);
    }

    public boolean hasReturns() {
        return returns != null && !returns.isEmpty() &&
                returns.stream().anyMatch(r -> r.getStatus() == SaleReturnStatus.CONFIRMED);
    }

    public java.math.BigDecimal getTotalReturnedAmount() {
        if (returns == null) {
            return java.math.BigDecimal.ZERO;
        }
        return returns.stream()
                .filter(r -> r.getStatus() == SaleReturnStatus.CONFIRMED)
                .map(SaleReturn::getTotalRefundAmount)
                .reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add);
    }
}