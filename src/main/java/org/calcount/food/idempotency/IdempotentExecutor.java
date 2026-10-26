package org.calcount.food.idempotency;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.SQLException;
import java.util.HexFormat;
import java.util.function.Supplier;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * Runs a write at most once per Idempotency-Key. The key row is inserted in the same transaction
 * as the business change, so they commit or roll back together:
 * <ol>
 *   <li>inserted: run the action, store its response in the row;</li>
 *   <li>already there (committed): same request hash replays the stored response, another hash
 *       is {@link IdempotencyKeyReuseException} (422);</li>
 *   <li>a concurrent duplicate waits on the first transaction's lock; past the lock timeout it
 *       gets {@link IdempotencyConflictException} (409).</li>
 * </ol>
 * A failed action rolls the key back, so the retry runs again. {@code request} is whatever
 * defines the request: the body plus any path or query parameter that changes the outcome.
 * Stored in {@code idempotency_keys}; old rows are removed by {@link IdempotencyCleanup}.
 */
@Service
public class IdempotentExecutor {

    private static final String LOCK_NOT_AVAILABLE = "55P03";

    private final JdbcClient jdbc;
    private final JsonMapper mapper;
    private final IdempotencyProperties properties;

    public IdempotentExecutor(JdbcClient jdbc, JsonMapper mapper, IdempotencyProperties properties) {
        this.jdbc = jdbc;
        // Sorted map keys: the request hash must be the same on every replica and after a restart.
        this.mapper = mapper.rebuild().enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS).build();
        this.properties = properties;
    }

    /**
     * Runs {@code action} once for this key and endpoint, or replays its stored response. Must run
     * inside the caller's business transaction, and the action's database writes join it: the key
     * row and the change commit or roll back together. If the action throws, nothing is stored.
     *
     * @param key the Idempotency-Key header
     * @param endpoint the route, e.g. "POST /entries"; the key is unique per endpoint
     * @param request what defines the request; serialized with sorted keys and hashed (SHA-256)
     * @param responseType type to read a stored body back as
     * @param action the business logic, called only by the request that owns the key
     * @return the action's response, or the stored one on a repeat
     * @throws IdempotencyKeyReuseException (422) if the key was used with a different request
     * @throws IdempotencyConflictException (409) if a concurrent request with this key holds the lock past the lock timeout
     */
    @Transactional
    public <T> IdempotentResponse<T> execute(String key, String endpoint, Object request,
            Class<T> responseType, Supplier<IdempotentResponse<T>> action) {
        String hash = sha256(mapper.writeValueAsString(request));
        if (!claim(key, endpoint, hash)) {
            return replay(key, endpoint, hash, responseType);
        }
        IdempotentResponse<T> result = action.get();
        jdbc.sql("""
                UPDATE idempotency_keys SET http_status = :status, response = CAST(:response AS jsonb)
                WHERE key = :key AND endpoint = :endpoint""")
                .param("status", result.status())
                .param("response", result.body() == null ? null : mapper.writeValueAsString(result.body()))
                .param("key", key)
                .param("endpoint", endpoint)
                .update();
        return result;
    }

    /**
     * True if this transaction inserted the key row and so owns the request. A duplicate in flight
     * blocks on the primary-key lock of the first insert, so a short transaction-local
     * {@code lock_timeout} turns an endless wait into a 409. It is restored right after, so the
     * business action keeps the normal timeout. The placeholder status 0 marks a row whose
     * response is not stored yet.
     */
    private boolean claim(String key, String endpoint, String hash) {
        String previous = jdbc.sql("SELECT current_setting('lock_timeout')").query(String.class).single();
        setLockTimeout(properties.lockTimeout().toMillis() + "ms");
        int inserted;
        try {
            inserted = jdbc.sql("""
                    INSERT INTO idempotency_keys (key, endpoint, request_hash, http_status)
                    VALUES (:key, :endpoint, :hash, 0)
                    ON CONFLICT DO NOTHING""")
                    .param("key", key)
                    .param("endpoint", endpoint)
                    .param("hash", hash)
                    .update();
        } catch (DataAccessException e) {
            if (isLockTimeout(e)) {
                throw new IdempotencyConflictException(key, endpoint, e);
            }
            throw e;
        }
        // The short timeout is only for waiting on a duplicate, not for the business action.
        setLockTimeout(previous);
        return inserted == 1;
    }

    /** Postgres reports a lock timeout as SQL state 55P03; Spring does not always classify it, so the cause chain is searched. */
    private static boolean isLockTimeout(DataAccessException e) {
        if (e instanceof CannotAcquireLockException) {
            return true;
        }
        for (Throwable cause = e; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sql && LOCK_NOT_AVAILABLE.equals(sql.getSQLState())) {
                return true;
            }
        }
        return false;
    }

    /** {@code set_config(..., true)}: lasts until the end of this transaction only. */
    private void setLockTimeout(String value) {
        jdbc.sql("SELECT set_config('lock_timeout', :value, true)").param("value", value)
                .query(String.class).single();
    }

    /** Reads the committed row of an earlier request and compares hashes. */
    private <T> IdempotentResponse<T> replay(String key, String endpoint, String hash, Class<T> responseType) {
        var stored = jdbc.sql("""
                SELECT request_hash, http_status, response::text AS response
                FROM idempotency_keys WHERE key = :key AND endpoint = :endpoint""")
                .param("key", key)
                .param("endpoint", endpoint)
                .query((rs, row) -> new Stored(rs.getString("request_hash"), rs.getInt("http_status"),
                        rs.getString("response")))
                .single();
        if (!stored.hash().equals(hash)) {
            throw new IdempotencyKeyReuseException(key, endpoint);
        }
        T body = stored.response() == null ? null : mapper.readValue(stored.response(), responseType);
        return new IdempotentResponse<>(stored.status(), body);
    }

    private record Stored(String hash, int status, String response) {}

    private static String sha256(String text) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
