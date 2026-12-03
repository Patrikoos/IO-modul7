-- Uruchom przez psql -X -f po potwierdzeniu UUID, loginu i e-maila uczestnika.
\set ON_ERROR_STOP on

BEGIN ISOLATION LEVEL READ COMMITTED;
LOCK TABLE users IN SHARE ROW EXCLUSIVE MODE;

-- Blokada serializuje równoległe nadania roli do końca transakcji.
-- Przy braku dopasowania \gset kończy skrypt błędem przed COMMIT.
UPDATE users
SET role = 'ADMIN'
WHERE id = :'account_id'::uuid
  AND login = :'account_login'
  AND lower(btrim(email) COLLATE "C") = lower(btrim(:'account_email') COLLATE "C")
  AND role = 'PARTICIPANT'
  AND is_active
  AND NOT EXISTS (SELECT 1 FROM users WHERE role = 'ADMIN')
RETURNING id AS granted_admin_id
\gset

COMMIT;
\echo Pierwszy administrator ma identyfikator :granted_admin_id
