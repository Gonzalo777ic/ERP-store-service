package com.valeerp.treasury.legacy;

import com.valeerp.kernel.access.RequiresPermission;
import com.valeerp.kernel.access.WritePermission;
import com.valeerp.store.service.model.Collection;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/store/collections")
public class CollectionController {

    private final CollectionService collectionService;

    public CollectionController(CollectionService collectionService) {
        this.collectionService = collectionService;
    }

    public record CollectionPayload(
            Long saleId,
            BigDecimal amount,
            Long paymentMethodId,
            String referenceNumber,
            LocalDateTime collectionDate
    ) {
    }

    public record CollectionResponse(
            Long id,
            Long saleId,
            BigDecimal amount,
            String currencyCode,
            String status,
            LocalDateTime collectionDate,
            String referenceNumber
    ) {
        static CollectionResponse from(Collection collection) {
            return new CollectionResponse(
                    collection.getId(),
                    collection.getSale().getId(),
                    collection.getAmount(),
                    collection.getCurrencyCode(),
                    collection.getStatus().name(),
                    collection.getCollectionDate(),
                    collection.getReferenceNumber()
            );
        }
    }

    @RequiresPermission(WritePermission.SALES_COLLECTION_CREATE)
    @PostMapping
    public ResponseEntity<CollectionResponse> createAndApplyCollection(@RequestBody CollectionPayload payload) {
        Collection collection = collectionService.register(payload.saleId(), payload.amount(),
                payload.paymentMethodId(), payload.referenceNumber(), payload.collectionDate());
        return new ResponseEntity<>(CollectionResponse.from(collection), HttpStatus.CREATED);
    }

    @GetMapping
    public List<CollectionResponse> getAllCollections() {
        return collectionService.list().stream().map(CollectionResponse::from).toList();
    }

    @GetMapping("/sale/{saleId}")
    public List<CollectionResponse> getCollectionsBySale(@PathVariable Long saleId) {
        return collectionService.listBySale(saleId).stream().map(CollectionResponse::from).toList();
    }

    @RequiresPermission(WritePermission.SALES_COLLECTION_WRITE)
    @PostMapping("/{id}/cancel")
    public CollectionResponse cancelCollection(@PathVariable Long id) {
        return CollectionResponse.from(collectionService.cancel(id));
    }

    /** Compatibilidad: anula el cobro sin borrarlo. */
    @RequiresPermission(WritePermission.SALES_COLLECTION_WRITE)
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteCollection(@PathVariable Long id) {
        collectionService.cancel(id);
        return ResponseEntity.noContent().build();
    }

    @RequiresPermission(WritePermission.SALES_COLLECTION_WRITE)
    @PostMapping("/{id}/confirm")
    public CollectionResponse confirmCollection(@PathVariable Long id) {
        return CollectionResponse.from(collectionService.confirm(id));
    }
}
