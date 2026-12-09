package com.legoshop.repository;

import com.legoshop.dto.AccountDTO;
import com.legoshop.repository.jdbc.LegacyConnectionBridge;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.util.Map;
import java.util.UUID;

public final class AccountSessionRepository {
    private AccountSessionRepository() {
    }

    private static NamedParameterJdbcTemplate jdbc() {
        return LegacyConnectionBridge.getInstance().namedJdbc();
    }

    // The guarded account update serializes logins and rechecks the verified credentials.
    public static boolean replace(AccountDTO verified, UUID token, String device, int ttlMinutes) {
        String sql = """
                WITH accepted AS (
                    UPDATE account
                    SET require_relogin = false, last_login = clock_timestamp()
                    WHERE id = :accountId AND status_id = :statusId AND role_id = :roleId
                      AND password = :password
                    RETURNING id
                )
                INSERT INTO account_session
                    (account_id, session_id, device_name, login_at, last_seen_at, expires_at)
                SELECT id, :token, :device, clock_timestamp(), clock_timestamp(),
                       clock_timestamp() + make_interval(mins => :ttl)
                FROM accepted
                ON CONFLICT (account_id) DO UPDATE SET
                    session_id = EXCLUDED.session_id, device_name = EXCLUDED.device_name,
                    login_at = EXCLUDED.login_at, last_seen_at = EXCLUDED.last_seen_at,
                    expires_at = EXCLUDED.expires_at
                """;
        return jdbc().update(sql, Map.of("accountId", verified.getId(), "statusId", verified.getStatusId(),
                "roleId", verified.getRoleId(), "password", verified.getPassword(), "token", token,
                "device", device, "ttl", ttlMinutes)) == 1;
    }

    public static boolean isActive(int accountId, UUID token) {
        return Boolean.TRUE.equals(jdbc().queryForObject("""
                SELECT EXISTS (SELECT 1 FROM account_session
                    WHERE account_id = :accountId AND session_id = :token AND expires_at > clock_timestamp())
                """, Map.of("accountId", accountId, "token", token), Boolean.class));
    }

    public static boolean heartbeat(int accountId, UUID token) {
        return jdbc().update("""
                UPDATE account_session SET last_seen_at = clock_timestamp()
                WHERE account_id = :accountId AND session_id = :token AND expires_at > clock_timestamp()
                """, Map.of("accountId", accountId, "token", token)) == 1;
    }

    public static void release(int accountId, UUID token) {
        jdbc().update("DELETE FROM account_session WHERE account_id = :accountId AND session_id = :token",
                Map.of("accountId", accountId, "token", token));
    }
}
