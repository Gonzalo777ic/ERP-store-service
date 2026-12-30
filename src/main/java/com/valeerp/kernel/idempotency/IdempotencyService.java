package com.valeerp.kernel.idempotency;

import com.valeerp.kernel.error.ApiProblemException;
import com.valeerp.kernel.error.ErrorCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;

/** Reserva y reutiliza claves de idempotencia por compañía, actor y operación. */
@Service
public class IdempotencyService {

    public static final String HEADER = "Idempotency-Key";
    public static final String REPLAYED_HEADER = "Idempotency-Replayed";

    private final JdbcTemplate jdbc;
    private final Clock clock;
    private final Duration expiry;

    public IdempotencyService(JdbcTemplate jdbc, Clock clock,
                              @Value("${valeerp.idempotency.expiry}") Duration expiry) {
        this.jdbc = jdbc;
        this.clock = clock;
        this.expiry = expiry;
    }

    public record Scope(Long companyId, String actor, String operation, String key) {
    }

    public record StoredResponse(int status, String contentType, String body) {
    }

    /** Devuelve la respuesta guardada para repetirla o {@code null} si la operación quedó reservada. */
    public StoredResponse claim(Scope scope, byte[] request) {
        if (scope.operation().length() > IdempotencyRecord.OPERATION_MAX) {
            throw ApiProblemException.invalid("La operación indicada no es válida");
        }
        if (scope.key().length() > IdempotencyRecord.KEY_MAX) {
            throw ApiProblemException.invalid("La clave de idempotencia es demasiado larga");
        }
        String hash = hash(request);
        Instant now = clock.instant();
        Timestamp created = Timestamp.from(now);
        Timestamp expires = Timestamp.from(now.plus(expiry));
        int claimed = jdbc.update("""
                INSERT INTO idempotency_records
                    (company_id, actor, operation, idempotency_key, request_hash, status, created_at, expires_at)
                VALUES (?, ?, ?, ?, ?, 'IN_PROGRESS', ?, ?)
                ON CONFLICT (company_id, actor, operation, idempotency_key) DO UPDATE
                SET request_hash = EXCLUDED.request_hash, status = 'IN_PROGRESS', response_status = NULL,
                    response_type = NULL, response_body = NULL,
                    created_at = EXCLUDED.created_at, expires_at = EXCLUDED.expires_at
                WHERE idempotency_records.expires_at <= EXCLUDED.created_at
                   OR (idempotency_records.status = 'FAILED'
                       AND idempotency_records.request_hash = EXCLUDED.request_hash)
                """, scope.companyId(), scope.actor(), scope.operation(), scope.key(), hash, created, expires);
        if (claimed == 1) {
            return null;
        }
        List<Existing> rows = jdbc.query("""
                SELECT request_hash, status, response_status, response_type, response_body
                FROM idempotency_records
                WHERE company_id = ? AND actor = ? AND operation = ? AND idempotency_key = ?
                """, (rs, i) -> new Existing(rs.getString(1), IdempotencyRecord.Status.valueOf(rs.getString(2)),
                new StoredResponse(rs.getInt(3), rs.getString(4), rs.getString(5))),
                scope.companyId(), scope.actor(), scope.operation(), scope.key());
        if (rows.isEmpty()) {
            throw new ApiProblemException(ErrorCode.IDEMPOTENCY_IN_PROGRESS, null);
        }
        Existing existing = rows.get(0);
        if (!existing.hash().equals(hash)) {
            throw new ApiProblemException(ErrorCode.IDEMPOTENCY_CONFLICT, null);
        }
        if (existing.status() != IdempotencyRecord.Status.COMPLETED) {
            throw new ApiProblemException(ErrorCode.IDEMPOTENCY_IN_PROGRESS, null);
        }
        return existing.response();
    }

    public void complete(Scope scope, StoredResponse response) {
        jdbc.update("""
                UPDATE idempotency_records
                SET status = 'COMPLETED', response_status = ?, response_type = ?, response_body = ?
                WHERE company_id = ? AND actor = ? AND operation = ? AND idempotency_key = ?
                """, response.status(), response.contentType(), response.body(),
                scope.companyId(), scope.actor(), scope.operation(), scope.key());
    }

    public void release(Scope scope) {
        jdbc.update("""
                UPDATE idempotency_records SET status = 'FAILED'
                WHERE company_id = ? AND actor = ? AND operation = ? AND idempotency_key = ?
                """, scope.companyId(), scope.actor(), scope.operation(), scope.key());
    }

    static String hash(byte[] request) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(request));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private record Existing(String hash, IdempotencyRecord.Status status, StoredResponse response) {
    }
}
