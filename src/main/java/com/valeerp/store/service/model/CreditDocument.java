package com.valeerp.store.service.model;

import lombok.Getter;
import com.valeerp.kernel.company.CompanyOwnedRecord;
import org.hibernate.annotations.Filter;
import com.valeerp.kernel.company.CompanyContext;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.valeerp.kernel.DomainException;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Filter(name = CompanyContext.FILTER)
@Table(name = "credit_documents")
@Getter
public class CreditDocument extends CompanyOwnedRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "accounts_receivable_id", nullable = false)
    @JsonIgnore
    private AccountsReceivable accountsReceivable;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CreditDocumentType type;

    @Column(name = "document_number")
    private String documentNumber;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(name = "issue_date", nullable = false)
    private LocalDate issueDate;

    @Column(name = "due_date", nullable = false)
    private LocalDate dueDate;


    @Column(name = "debtor_name")
    private String debtorName;

    @Column(name = "debtor_id_number")
    private String debtorIdNumber;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "creditor_entity_id", nullable = false)
    private LegalEntity creditor;

    @Column(name = "guarantor_name")
    private String guarantorName;

    @Column(name = "guarantor_id_number")
    private String guarantorIdNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CreditDocumentStatus status;

    @Column(columnDefinition = "TEXT")
    private String legalNotes;


    @Column(name = "place_of_issue")
    private String placeOfIssue;

    @Column(name = "place_of_payment")
    private String placeOfPayment;

    /** Anula el título valor y lo conserva en el historial. */
    public void cancel() {
        if (status == CreditDocumentStatus.CANCELLED) {
            throw new DomainException("El documento ya está anulado");
        }
        if (status == CreditDocumentStatus.EXECUTED) {
            throw new DomainException("Un documento ejecutado no se puede anular");
        }
        this.status = CreditDocumentStatus.CANCELLED;
    }

    public void changeStatus(CreditDocumentStatus next) {
        if (next == CreditDocumentStatus.CANCELLED) {
            cancel();
            return;
        }
        if (status == CreditDocumentStatus.CANCELLED) {
            throw new DomainException("Un documento anulado no admite cambios de estado");
        }
        this.status = next;
    }

    protected CreditDocument() {
    }

    public record Draft(CreditDocumentType type, String documentNumber, BigDecimal amount, LocalDate issueDate,
                        LocalDate dueDate, String debtorName, String debtorIdNumber, String guarantorName,
                        String guarantorIdNumber, String legalNotes, String placeOfIssue, String placeOfPayment) {
    }

    public static CreditDocument draft(AccountsReceivable receivable, LegalEntity creditor, Draft draft) {
        if (draft.amount() == null || draft.amount().signum() <= 0) {
            throw new DomainException("El importe del documento debe ser mayor que cero");
        }
        CreditDocument document = new CreditDocument();
        document.accountsReceivable = receivable;
        document.creditor = creditor;
        document.type = draft.type();
        document.documentNumber = draft.documentNumber();
        document.amount = draft.amount();
        document.issueDate = draft.issueDate();
        document.dueDate = draft.dueDate();
        document.debtorName = draft.debtorName();
        document.debtorIdNumber = draft.debtorIdNumber();
        document.guarantorName = draft.guarantorName();
        document.guarantorIdNumber = draft.guarantorIdNumber();
        document.legalNotes = draft.legalNotes();
        document.placeOfIssue = draft.placeOfIssue();
        document.placeOfPayment = draft.placeOfPayment();
        document.status = CreditDocumentStatus.DRAFT;
        return document;
    }
}
