package com.valeerp.reports;

/** Error de aplicación cuando otro contexto no entrega los datos del reporte. */
public class ReportSourceUnavailableException extends RuntimeException {

    public static final String CODE = "REPORT_SOURCE_UNAVAILABLE";

    public ReportSourceUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
