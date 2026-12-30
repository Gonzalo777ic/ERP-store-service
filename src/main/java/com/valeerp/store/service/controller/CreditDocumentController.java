package com.valeerp.store.service.controller;

import com.valeerp.kernel.access.RequiresPermission;
import com.valeerp.kernel.access.WritePermission;
import com.valeerp.kernel.error.ApiProblemException;
import com.valeerp.kernel.error.ErrorCode;
import com.valeerp.store.service.model.*;
import com.valeerp.store.service.repository.AccountsReceivableRepository;
import com.valeerp.store.service.repository.CreditDocumentRepository;
import com.valeerp.store.service.repository.LegalEntityRepository;
import com.valeerp.store.service.service.CreditDocumentPdfService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/store/credit-documents")
@RequiredArgsConstructor
public class CreditDocumentController {

    @Autowired
    private CreditDocumentPdfService pdfService;

    private final CreditDocumentRepository creditDocumentRepository;
    private final AccountsReceivableRepository arRepository;
    private final LegalEntityRepository legalEntityRepository;

    @Data
    public static class CreditDocumentPayload {
        private Long accountsReceivableId;
        private String type;
        private BigDecimal amount;
        private LocalDate issueDate;
        private LocalDate dueDate;

        private String debtorName;
        private String debtorIdNumber;

        private Long creditorEntityId;

        private String guarantorName;
        private String guarantorIdNumber;

        private String documentNumber;
        private String legalNotes;
        private String placeOfIssue;
        private String placeOfPayment;
    }
    @GetMapping("/ar/{arId}")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_USER')")
    public ResponseEntity<List<CreditDocument>> getByAccount(@PathVariable Long arId) {
        return ResponseEntity.ok(creditDocumentRepository.findByAccountsReceivableId(arId));
    }

    @GetMapping("/legal-entities")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_USER')")
    public ResponseEntity<List<LegalEntity>> getAllLegalEntities() {
        return ResponseEntity.ok(legalEntityRepository.findAll());
    }

    @RequiresPermission(WritePermission.SALES_CREDIT_DOCUMENT_CREATE)
    @PostMapping
    @Transactional
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_USER')")
    public ResponseEntity<?> create(@RequestBody CreditDocumentPayload payload) {

        AccountsReceivable ar = arRepository.findById(payload.getAccountsReceivableId())
                .orElseThrow(() -> new RuntimeException("Cuenta por cobrar no encontrada"));

        LegalEntity creditorEntity;

        if (payload.getCreditorEntityId() != null) {
            creditorEntity = legalEntityRepository.findById(payload.getCreditorEntityId())
                    .orElseThrow(() -> new RuntimeException("Entidad legal acreedora no encontrada"));
        } else {
            creditorEntity = legalEntityRepository.findAll().stream().findFirst()
                    .orElseThrow(() -> new RuntimeException("No hay ninguna Entidad Legal registrada en el sistema."));
        }

        CreditDocument doc = CreditDocument.draft(ar, creditorEntity, new CreditDocument.Draft(
                CreditDocumentType.valueOf(payload.getType()), payload.getDocumentNumber(), payload.getAmount(),
                payload.getIssueDate(), payload.getDueDate(), payload.getDebtorName(), payload.getDebtorIdNumber(),
                payload.getGuarantorName(), payload.getGuarantorIdNumber(), payload.getLegalNotes(),
                payload.getPlaceOfIssue(), payload.getPlaceOfPayment()));

        return ResponseEntity.ok(creditDocumentRepository.save(doc));
    }

    @RequiresPermission(WritePermission.SALES_CREDIT_DOCUMENT_WRITE)
    @PatchMapping("/{id}/status")
    @Transactional
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN')")
    public ResponseEntity<?> updateStatus(@PathVariable Long id, @RequestParam String status) {
        return creditDocumentRepository.findById(id).map(doc -> {
            doc.changeStatus(CreditDocumentStatus.valueOf(status));
            return ResponseEntity.ok(creditDocumentRepository.save(doc));
        }).orElseThrow(CreditDocumentController::notFound);
    }

    @RequiresPermission(WritePermission.SALES_CREDIT_DOCUMENT_WRITE)
    @PostMapping("/{id}/cancel")
    @Transactional
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_USER')")
    public ResponseEntity<CreditDocument> cancel(@PathVariable Long id) {
        return creditDocumentRepository.findById(id).map(doc -> {
            doc.cancel();
            return ResponseEntity.ok(creditDocumentRepository.save(doc));
        }).orElseThrow(CreditDocumentController::notFound);
    }

    /** Compatibilidad: anula el documento sin borrarlo. */
    @RequiresPermission(WritePermission.SALES_CREDIT_DOCUMENT_WRITE)
    @DeleteMapping("/{id}")
    @Transactional
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_USER')")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        return creditDocumentRepository.findById(id).map(doc -> {
            doc.cancel();
            creditDocumentRepository.save(doc);
            return ResponseEntity.noContent().<Void>build();
        }).orElseThrow(CreditDocumentController::notFound);
    }


    @GetMapping("/{id}/pdf")
    public ResponseEntity<?> getPdf(@PathVariable Long id) {
        try {
            byte[] pdfBytes = pdfService.generatePdf(id);

            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=documento_" + id + ".pdf")
                    .contentType(MediaType.APPLICATION_PDF)
                    .body(pdfBytes);

        } catch (IllegalStateException e) {

            throw new ApiProblemException(ErrorCode.ACCESS_DENIED, e.getMessage());
        } catch (Exception e) {
            throw new ApiProblemException(ErrorCode.INTERNAL_ERROR, "Error generando el documento");
        }
    }

    private static ApiProblemException notFound() {
        return ApiProblemException.notFound("Documento de crédito no encontrado");
    }


}