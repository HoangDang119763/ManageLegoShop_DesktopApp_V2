BEGIN;
-- Adapted from Data/postgresql/03_triggers.sql; schema only, no business records.
CREATE FUNCTION touch_updated_at() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF NEW IS DISTINCT FROM OLD AND NEW.updated_at IS NOT DISTINCT FROM OLD.updated_at THEN
        NEW.updated_at := statement_timestamp();
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER touch_updated_at BEFORE UPDATE ON category FOR EACH ROW EXECUTE FUNCTION touch_updated_at();
CREATE TRIGGER touch_updated_at BEFORE UPDATE ON customer FOR EACH ROW EXECUTE FUNCTION touch_updated_at();
CREATE TRIGGER touch_updated_at BEFORE UPDATE ON department FOR EACH ROW EXECUTE FUNCTION touch_updated_at();
CREATE TRIGGER touch_updated_at BEFORE UPDATE ON employee FOR EACH ROW EXECUTE FUNCTION touch_updated_at();
CREATE TRIGGER touch_updated_at BEFORE UPDATE ON position FOR EACH ROW EXECUTE FUNCTION touch_updated_at();
CREATE TRIGGER touch_updated_at BEFORE UPDATE ON product FOR EACH ROW EXECUTE FUNCTION touch_updated_at();
CREATE TRIGGER touch_updated_at BEFORE UPDATE ON role FOR EACH ROW EXECUTE FUNCTION touch_updated_at();

CREATE FUNCTION revoke_changed_account_session() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.password IS DISTINCT FROM OLD.password
       OR NEW.role_id IS DISTINCT FROM OLD.role_id
       OR NEW.status_id IS DISTINCT FROM OLD.status_id
       OR NEW.require_relogin IS TRUE THEN
        DELETE FROM account_session WHERE account_id = NEW.id;
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER revoke_changed_account_session
AFTER UPDATE OF password, role_id, status_id, require_relogin ON account
FOR EACH ROW EXECUTE FUNCTION revoke_changed_account_session();

CREATE FUNCTION revoke_role_sessions() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP <> 'INSERT' THEN
        UPDATE account SET require_relogin = true WHERE role_id = OLD.role_id;
    END IF;
    IF TG_OP <> 'DELETE' THEN
        UPDATE account SET require_relogin = true WHERE role_id = NEW.role_id;
    END IF;
    RETURN NULL;
END;
$$;

CREATE TRIGGER revoke_role_sessions
AFTER INSERT OR UPDATE OR DELETE ON role_permission
FOR EACH ROW EXECUTE FUNCTION revoke_role_sessions();
COMMIT;
