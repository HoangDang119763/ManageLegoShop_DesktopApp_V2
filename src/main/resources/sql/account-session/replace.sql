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
