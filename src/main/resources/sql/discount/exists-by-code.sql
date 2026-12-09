SELECT 1 FROM discount WHERE UPPER(code) = UPPER(?) AND code != COALESCE(?, '') LIMIT 1
