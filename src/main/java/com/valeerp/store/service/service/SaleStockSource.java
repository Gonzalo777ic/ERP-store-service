package com.valeerp.store.service.service;

import com.valeerp.sales.StockClient;
import com.valeerp.sales.StockSource;
import com.valeerp.store.service.model.SaleStatus;
import com.valeerp.store.service.repository.SaleRepository;
import org.springframework.stereotype.Component;

@Component
public class SaleStockSource implements StockSource {

    private final SaleRepository saleRepository;

    public SaleStockSource(SaleRepository saleRepository) {
        this.saleRepository = saleRepository;
    }

    @Override
    public String referenceService() {
        return StockClient.SALES;
    }

    @Override
    public boolean isCommitted(Long referenceId) {
        return saleRepository.findById(referenceId)
                .filter(sale -> sale.getStatus() != SaleStatus.CANCELADA)
                .isPresent();
    }
}
