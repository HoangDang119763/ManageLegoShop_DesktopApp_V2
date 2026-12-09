SELECT EXISTS (SELECT 1 FROM account_session
    WHERE account_id = :accountId AND session_id = :token AND expires_at > clock_timestamp())
