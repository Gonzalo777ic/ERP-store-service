package com.valeerp.treasury;

import com.valeerp.kernel.DomainException;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Lee un extracto CSV con cabecera. Columnas: fecha, descripcion, importe (con signo) y referencia opcional.
 * En lugar de importe se aceptan cargo y abono.
 */
final class BankStatementCsvParser {

    static final String TEMPLATE = "fecha,descripcion,importe,referencia";

    private static final List<String> DATE = List.of("fecha", "date", "fecha_operacion");
    private static final List<String> DESCRIPTION = List.of("descripcion", "description", "concepto", "detalle");
    private static final List<String> AMOUNT = List.of("importe", "monto", "amount");
    private static final List<String> DEBIT = List.of("cargo", "debito", "debe", "debit");
    private static final List<String> CREDIT = List.of("abono", "credito", "haber", "credit");
    private static final List<String> REFERENCE = List.of("referencia", "reference", "operacion", "nro_operacion");
    private static final List<DateTimeFormatter> DATE_FORMATS = List.of(
            DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT),
            DateTimeFormatter.ofPattern("d/M/uuuu").withResolverStyle(ResolverStyle.STRICT),
            DateTimeFormatter.ofPattern("d-M-uuuu").withResolverStyle(ResolverStyle.STRICT)
    );

    record Row(LocalDate date, String description, BigDecimal amount, String reference) {
    }

    private BankStatementCsvParser() {
    }

    static List<Row> parse(String content) {
        if (content == null || content.isBlank()) {
            throw new DomainException("El archivo CSV está vacío");
        }
        String text = content.startsWith("\uFEFF") ? content.substring(1) : content;
        String[] lines = text.split("\\r?\\n|\\r");
        int headerIndex = 0;
        while (headerIndex < lines.length && lines[headerIndex].isBlank()) {
            headerIndex++;
        }
        String header = lines[headerIndex];
        char separator = detectSeparator(header);
        Map<String, Integer> columns = new HashMap<>();
        List<String> names = split(header, separator, headerIndex + 1);
        for (int i = 0; i < names.size(); i++) {
            columns.putIfAbsent(normalize(names.get(i)), i);
        }
        int date = require(columns, DATE, "fecha");
        int description = require(columns, DESCRIPTION, "descripcion");
        Integer amount = find(columns, AMOUNT);
        Integer debit = find(columns, DEBIT);
        Integer credit = find(columns, CREDIT);
        Integer reference = find(columns, REFERENCE);
        if (amount == null && (debit == null || credit == null)) {
            throw new DomainException("Falta la columna importe (o las columnas cargo y abono)");
        }

        List<Row> rows = new ArrayList<>();
        for (int i = headerIndex + 1; i < lines.length; i++) {
            if (lines[i].isBlank()) {
                continue;
            }
            int rowNumber = i + 1;
            List<String> cells = split(lines[i], separator, rowNumber);
            String detail = cell(cells, description);
            if (detail.isEmpty()) {
                throw error(rowNumber, "la descripción es obligatoria");
            }
            if (detail.length() > TreasuryPolicy.CONCEPT_MAX_LENGTH) {
                throw error(rowNumber, "la descripción es demasiado larga");
            }
            String ref = reference == null ? "" : cell(cells, reference);
            if (ref.length() > TreasuryPolicy.REFERENCE_MAX_LENGTH) {
                throw error(rowNumber, "la referencia es demasiado larga");
            }
            BigDecimal value;
            if (amount != null) {
                value = number(cell(cells, amount), rowNumber, false);
            } else {
                value = number(cell(cells, credit), rowNumber, true).abs()
                        .subtract(number(cell(cells, debit), rowNumber, true).abs());
            }
            rows.add(new Row(date(cell(cells, date), rowNumber), detail, value, ref.isEmpty() ? null : ref));
            if (rows.size() > TreasuryPolicy.BANK_STATEMENT_MAX_LINES) {
                throw new DomainException("El extracto excede el máximo de " + TreasuryPolicy.BANK_STATEMENT_MAX_LINES + " líneas");
            }
        }
        return rows;
    }

    private static char detectSeparator(String header) {
        long commas = header.chars().filter(c -> c == ',').count();
        long semicolons = header.chars().filter(c -> c == ';').count();
        long tabs = header.chars().filter(c -> c == '\t').count();
        if (tabs > commas && tabs > semicolons) {
            return '\t';
        }
        return semicolons > commas ? ';' : ',';
    }

    private static List<String> split(String line, char separator, int rowNumber) {
        List<String> cells = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                if (quoted && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    current.append('"');
                    i++;
                } else {
                    quoted = !quoted;
                }
            } else if (c == separator && !quoted) {
                cells.add(current.toString().trim());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        if (quoted) {
            throw error(rowNumber, "comillas sin cerrar");
        }
        cells.add(current.toString().trim());
        return cells;
    }

    private static String normalize(String name) {
        return Normalizer.normalize(name, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .trim()
                .replaceAll("[\\s.-]+", "_");
    }

    private static Integer find(Map<String, Integer> columns, List<String> aliases) {
        for (String alias : aliases) {
            Integer index = columns.get(alias);
            if (index != null) {
                return index;
            }
        }
        return null;
    }

    private static int require(Map<String, Integer> columns, List<String> aliases, String label) {
        Integer index = find(columns, aliases);
        if (index == null) {
            throw new DomainException("Falta la columna " + label + " en la cabecera del CSV");
        }
        return index;
    }

    private static String cell(List<String> cells, int index) {
        return index < cells.size() ? cells.get(index) : "";
    }

    private static LocalDate date(String raw, int rowNumber) {
        for (DateTimeFormatter format : DATE_FORMATS) {
            try {
                return LocalDate.parse(raw, format);
            } catch (DateTimeParseException ignored) {
                // Se prueba el siguiente formato admitido.
            }
        }
        throw error(rowNumber, "fecha inválida \"" + raw + "\" (usa AAAA-MM-DD o DD/MM/AAAA)");
    }

    private static BigDecimal number(String raw, int rowNumber, boolean blankIsZero) {
        if (raw.isEmpty() && blankIsZero) {
            return BigDecimal.ZERO;
        }
        String value = raw.replace(" ", "");
        boolean negative = value.startsWith("(") && value.endsWith(")");
        if (negative) {
            value = value.substring(1, value.length() - 1);
        }
        int comma = value.lastIndexOf(',');
        int dot = value.lastIndexOf('.');
        if (comma >= 0 && dot >= 0) {
            value = comma > dot ? value.replace(".", "").replace(',', '.') : value.replace(",", "");
        } else if (comma >= 0) {
            value = value.indexOf(',') == comma ? value.replace(',', '.') : value.replace(",", "");
        }
        try {
            BigDecimal parsed = new BigDecimal(value);
            return negative ? parsed.negate() : parsed;
        } catch (NumberFormatException ex) {
            throw error(rowNumber, "importe inválido \"" + raw + "\"");
        }
    }

    private static DomainException error(int rowNumber, String message) {
        return new DomainException("Fila " + rowNumber + " del CSV: " + message);
    }
}
