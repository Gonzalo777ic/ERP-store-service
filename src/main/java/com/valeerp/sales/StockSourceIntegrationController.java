package com.valeerp.sales;

import com.valeerp.kernel.DomainException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Permite a inventario distinguir reservas huérfanas de documentos confirmados. */
@RestController
public class StockSourceIntegrationController {

    private final List<StockSource> sources;

    public StockSourceIntegrationController(List<StockSource> sources) {
        this.sources = sources;
    }

    @GetMapping("/api/integration/stock-sources/{service}/{id}")
    @Transactional(readOnly = true)
    public SourceState state(@PathVariable String service, @PathVariable Long id) {
        return sources.stream()
                .filter(source -> source.referenceService().equals(service))
                .map(source -> new SourceState(source.isCommitted(id)))
                .findFirst()
                .orElseThrow(() -> new DomainException("Origen de stock desconocido: " + service));
    }

    public record SourceState(boolean committed) {
    }
}
