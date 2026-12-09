UPDATE account_session SET last_seen_at = clock_timestamp()
WHERE account_id = :accountId AND session_id = :token AND expires_at > clock_timestamp()
