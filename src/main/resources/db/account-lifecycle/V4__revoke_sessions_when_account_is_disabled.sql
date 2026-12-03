-- IO already has this column. The original standalone schema does not.
ALTER TABLE users ADD COLUMN IF NOT EXISTS is_active boolean NOT NULL DEFAULT true;

UPDATE user_sessions AS session
SET is_active = false
FROM users AS owner
WHERE session.user_id = owner.id AND session.is_active AND NOT owner.is_active;

CREATE FUNCTION revoke_sessions_for_disabled_account() RETURNS trigger
LANGUAGE plpgsql
SET search_path FROM CURRENT
AS $$
BEGIN
    UPDATE user_sessions SET is_active = false WHERE user_id = NEW.id AND is_active;
    RETURN NEW;
END;
$$;

CREATE TRIGGER users_revoke_sessions_on_disable
AFTER UPDATE OF is_active ON users
FOR EACH ROW
WHEN (OLD.is_active AND NOT NEW.is_active)
EXECUTE FUNCTION revoke_sessions_for_disabled_account();
