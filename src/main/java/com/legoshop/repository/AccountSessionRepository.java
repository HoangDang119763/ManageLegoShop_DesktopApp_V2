package com.legoshop.repository;

import com.legoshop.repository.jdbc.SqlLoader;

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
        String sql = SqlLoader.sql("account-session/replace.sql");
        return jdbc().update(sql, Map.of("accountId", verified.getId(), "statusId", verified.getStatusId(),
                "roleId", verified.getRoleId(), "password", verified.getPassword(), "token", token,
                "device", device, "ttl", ttlMinutes)) == 1;
    }

    public static boolean isActive(int accountId, UUID token) {
        return Boolean.TRUE.equals(jdbc().queryForObject(SqlLoader.sql("account-session/is-active.sql"), Map.of("accountId", accountId, "token", token), Boolean.class));
    }

    public static boolean heartbeat(int accountId, UUID token) {
        return jdbc().update(SqlLoader.sql("account-session/heartbeat.sql"), Map.of("accountId", accountId, "token", token)) == 1;
    }

    public static void release(int accountId, UUID token) {
        jdbc().update(SqlLoader.sql("account-session/release.sql"),
                Map.of("accountId", accountId, "token", token));
    }
}
