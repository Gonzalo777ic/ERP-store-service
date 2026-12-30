package com.valeerp.kernel.api;

import com.valeerp.kernel.error.ApiProblemException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Map;

/** Construye la paginación de servidor con tamaño máximo y orden permitido. */
@Component
public class PageQueryFactory {

    private static final String ID = "id";

    private final int defaultSize;
    private final int maxSize;

    public PageQueryFactory(@Value("${valeerp.pagination.default-size}") int defaultSize,
                            @Value("${valeerp.pagination.max-size}") int maxSize) {
        this.defaultSize = defaultSize;
        this.maxSize = maxSize;
    }

    /**
     * @param sortable campos públicos permitidos y su propiedad en la entidad
     */
    public Pageable create(Integer page, Integer size, String sort, Map<String, String> sortable, Sort fallback) {
        int number = page == null ? 0 : page;
        int limit = size == null ? defaultSize : size;
        if (number < 0) {
            throw ApiProblemException.invalid("La página no puede ser negativa");
        }
        if (limit < 1 || limit > maxSize) {
            throw ApiProblemException.invalid("El tamaño de página debe estar entre 1 y " + maxSize);
        }
        Sort order = sort == null || sort.isBlank() ? fallback : parse(sort, sortable);
        if (order.getOrderFor(ID) == null) {
            order = order.and(Sort.by(Sort.Direction.DESC, ID));
        }
        return PageRequest.of(number, limit, order);
    }

    private static Sort parse(String sort, Map<String, String> sortable) {
        String[] parts = sort.split(",", -1);
        String property = sortable.get(parts[0].trim());
        if (property == null || parts.length > 2) {
            throw ApiProblemException.invalid("No se puede ordenar por " + parts[0].trim()
                    + ". Campos permitidos: " + String.join(", ", sortable.keySet().stream().sorted().toList()));
        }
        Sort.Direction direction = Sort.Direction.ASC;
        if (parts.length == 2) {
            direction = switch (parts[1].trim().toLowerCase(Locale.ROOT)) {
                case "asc" -> Sort.Direction.ASC;
                case "desc" -> Sort.Direction.DESC;
                default -> throw ApiProblemException.invalid("La dirección de orden debe ser asc o desc");
            };
        }
        return Sort.by(direction, property);
    }

    public static String likePattern(String q) {
        if (q == null || q.isBlank()) {
            return null;
        }
        String escaped = q.trim().toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return "%" + escaped + "%";
    }
}
