-- Run as the schema owner after loading explicit IDs, before opening app connections.
DO $$
DECLARE
    identity_column record;
    sequence_name regclass;
    maximum_id bigint;
    next_id bigint;
    minimum_next_id bigint;
BEGIN
    FOR identity_column IN
        SELECT table_schema, table_name, column_name, identity_start::bigint AS start_value
        FROM information_schema.columns
        WHERE table_schema = current_schema() AND is_identity = 'YES'
    LOOP
        sequence_name := pg_get_serial_sequence(
            format('%I.%I', identity_column.table_schema, identity_column.table_name),
            identity_column.column_name
        );
        EXECUTE format('SELECT max(%I) FROM %I.%I', identity_column.column_name,
            identity_column.table_schema, identity_column.table_name) INTO maximum_id;
        EXECUTE format('SELECT last_value + CASE WHEN is_called THEN 1 ELSE 0 END FROM %s',
            sequence_name) INTO next_id;
        minimum_next_id := greatest(identity_column.start_value, coalesce(maximum_id + 1, 1), next_id);
        PERFORM setval(sequence_name, minimum_next_id, false);
    END LOOP;
END;
$$;
