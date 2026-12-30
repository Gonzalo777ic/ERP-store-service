package com.valeerp.store.service.service;

import com.valeerp.store.service.model.*;
import com.valeerp.store.service.repository.SaleRepository;
import com.valeerp.store.service.repository.SalesDocumentRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
public class SalesDocumentService {

    @Autowired
    private SalesDocumentRepository documentRepository;

    @Autowired
    private SaleRepository saleRepository;

    @Autowired
    private SalesDocumentPdfService pdfService;

    /**
     * EMISIÓN: Crea el documento lógico en base de datos.
     * No genera el PDF aquí, solo prepara los datos y asigna correlativos.
     */
    @Transactional
    public SalesDocument issueDocument(Long saleId, SalesDocumentType type) {

        Sale sale = saleRepository.findById(saleId)
                .orElseThrow(() -> new RuntimeException("Venta no encontrada: " + saleId));

        String series = (type == SalesDocumentType.FACTURA) ? "F001" : "B001";

        long count = documentRepository.countBySeries(series);
        String number = String.format("%08d", count + 1);

        SalesDocument doc = SalesDocument.issue(sale, type, series, number, sale.getTotalAmount(), null);

        return documentRepository.save(doc);
    }

    /**
     * GENERACIÓN: Busca el documento y pide al especialista visual que dibuje.
     */
    @Transactional(readOnly = true)
    public byte[] generatePdf(Long documentId) {
        SalesDocument doc = documentRepository.findById(documentId)
                .orElseThrow(() -> new RuntimeException("Documento no encontrado: " + documentId));

        return pdfService.generatePdf(doc);
    }


    @Transactional
    public SalesDocument issueCreditNote(Long saleId, BigDecimal amount, String reason) {
        Sale sale = saleRepository.findById(saleId)
                .orElseThrow(() -> new com.valeerp.kernel.DomainException("Venta no encontrada"));

        boolean isFactura = SaleTypeEnum.FACTURA == sale.getType();
        String series = isFactura ? "FC01" : "BC01";

        long count = documentRepository.countBySeries(series);
        String number = String.format("%08d", count + 1);

        SalesDocument doc = SalesDocument.issue(sale, SalesDocumentType.NOTA_CREDITO, series, number, amount, reason);

        return documentRepository.save(doc);
    }

    @Transactional
    public SalesDocument voidCreditNote(Long documentId, String reason) {
        SalesDocument doc = documentRepository.findById(documentId)
                .orElseThrow(() -> new com.valeerp.kernel.DomainException("Documento no encontrado"));
        if (doc.getType() != SalesDocumentType.NOTA_CREDITO) {
            throw new com.valeerp.kernel.DomainException("Solo una nota de crédito se anula por este caso de uso");
        }
        doc.voidDocument(reason);
        return documentRepository.save(doc);
    }
}