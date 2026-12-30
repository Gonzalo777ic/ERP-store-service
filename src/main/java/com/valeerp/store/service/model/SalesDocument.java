package com.valeerp.store.service.model;

import lombok.Getter;
import com.valeerp.kernel.company.CompanyOwnedRecord;
import org.hibernate.annotations.Filter;
import com.valeerp.kernel.company.CompanyContext;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Filter(name = CompanyContext.FILTER)
@Table(name = "sales_documents")
@Getter
public class SalesDocument extends CompanyOwnedRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sale_id", nullable = false)
    @JsonIgnore
    private Sale sale;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SalesDocumentType type;

    @Column(nullable = false, length = 4)
    private String series;

    @Column(nullable = false, length = 20)
    private String number;

    @Column(name = "issue_date", nullable = false)
    private LocalDateTime issueDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SalesDocumentStatus status;

    @Column(name = "total_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal totalAmount;


    @Column(name = "digest_value")
    private String digestValue;

    @Column(name = "pdf_url")
    private String pdfUrl;

    @Column(name = "xml_url")
    private String xmlUrl;

    @Column(name = "cdr_url")
    private String cdrUrl;

    @Column(name = "response_message", columnDefinition = "TEXT")
    private String responseMessage;

    public String getFullDocumentId() {
        return series + "-" + number;
    }

    /**
     * Anulación lógica del comprobante (contra-documento vía estado VOIDED). No delete físico.
     */
    public void voidDocument(String reason) {
        if (this.status == SalesDocumentStatus.VOIDED) {
            throw new com.valeerp.kernel.DomainException("El documento ya está anulado");
        }
        this.status = SalesDocumentStatus.VOIDED;
        this.responseMessage = reason;
    }

    protected SalesDocument() {
    }

    public static SalesDocument issue(Sale sale, SalesDocumentType type, String series, String number,
                                      BigDecimal totalAmount, String message) {
        SalesDocument document = new SalesDocument();
        document.sale = sale;
        document.type = type;
        document.series = series;
        document.number = number;
        document.issueDate = LocalDateTime.now();
        document.status = SalesDocumentStatus.ISSUED;
        document.totalAmount = totalAmount == null ? BigDecimal.ZERO : totalAmount;
        document.responseMessage = message;
        return document;
    }
}
