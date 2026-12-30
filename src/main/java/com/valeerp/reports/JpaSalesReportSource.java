package com.valeerp.reports;

import com.valeerp.store.service.model.Sale;
import com.valeerp.store.service.model.SaleReturn;
import com.valeerp.store.service.model.SaleReturnStatus;
import com.valeerp.store.service.model.SaleStatus;
import com.valeerp.store.service.repository.SaleRepository;
import com.valeerp.store.service.repository.SaleReturnRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Component
public class JpaSalesReportSource implements SalesReportSource {

    private final SaleRepository saleRepository;
    private final SaleReturnRepository returnRepository;

    public JpaSalesReportSource(SaleRepository saleRepository, SaleReturnRepository returnRepository) {
        this.saleRepository = saleRepository;
        this.returnRepository = returnRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Document> issuedSales(LocalDate from, LocalDate toExclusive) {
        LocalDateTime start = from.atStartOfDay();
        LocalDateTime end = toExclusive.atStartOfDay();
        return saleRepository.findBySaleDateBetween(start, end).stream()
                .filter(sale -> sale.getStatus() == SaleStatus.EMITIDA && sale.getSaleDate().isBefore(end))
                .map(JpaSalesReportSource::toDocument)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Document> confirmedReturns(LocalDate from, LocalDate toExclusive) {
        LocalDateTime start = from.atStartOfDay();
        LocalDateTime end = toExclusive.atStartOfDay();
        return returnRepository.findByStatus(SaleReturnStatus.CONFIRMED).stream()
                .filter(saleReturn -> !saleReturn.getReturnDate().isBefore(start)
                        && saleReturn.getReturnDate().isBefore(end))
                .filter(saleReturn -> saleReturn.getSale().getStatus() == SaleStatus.EMITIDA)
                .map(JpaSalesReportSource::toDocument)
                .toList();
    }

    private static Document toDocument(Sale sale) {
        List<Line> lines = sale.getDetails() == null ? List.of() : sale.getDetails().stream()
                .map(detail -> new Line(detail.getProductId(), detail.getQuantity(),
                        ReportPolicy.money(detail.getSubtotal())))
                .toList();
        return new Document(sale.getSaleDate().toLocalDate(), ReportPolicy.money(sale.getTotalAmount()), lines);
    }

    private static Document toDocument(SaleReturn saleReturn) {
        List<Line> lines = saleReturn.getDetails().stream()
                .map(detail -> new Line(detail.getOriginalSaleDetail().getProductId(), detail.getQuantity(),
                        ReportPolicy.money(detail.getSubtotal())))
                .toList();
        return new Document(saleReturn.getReturnDate().toLocalDate(),
                ReportPolicy.money(saleReturn.getTotalRefundAmount()), lines);
    }
}
