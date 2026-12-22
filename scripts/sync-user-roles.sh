#!/usr/bin/env bash
#
# Add the Keycloak client roles that are missing in the PMS table user_roles.
# ADD-ONLY: it never deletes a role and never writes to any other table.
#
#   1. MODE=export bash scripts/assign-employee-role.sh      -> keycloak-roles-*.csv
#   2. PSQL="..." ROLES_CSV=<file> bash scripts/sync-user-roles.sh      (dry run)
#   3. back up the database with pg_dump -Fc
#   4. PSQL="..." ROLES_CSV=<file> MODE=apply PLAN=<from 2> BACKUP_FILE=<file> \
#        bash scripts/sync-user-roles.sh
#
# Parameters (environment variables):
#   PSQL         psql command incl. connection options, WITHOUT a password. e.g.
#                "psql -w -h localhost -U postgres -d performance_tracker" or
#                "sudo docker exec -i performance-postgres psql -U <user> -d <db>"
#   ROLES_CSV    keycloak_id,username,role as written by MODE=export
#   MODE         dry-run | apply                                (default: dry-run)
#   PLAN         apply only: the plan id printed by the dry run. If the set of
#                rows to add is no longer the reviewed one, nothing is written
#   BACKUP_FILE  apply only: the pg_dump -Fc file made just before
#   ENV_NAME     label used in file names                       (default: dev, or prod with sudo)
#   OUT_DIR      where result files go                          (default: role-output/ next to this script)

set -uo pipefail

die() { echo "ERROR: $*" >&2; exit 1; }

PSQL=${PSQL:-}
ROLES_CSV=${ROLES_CSV:-}
MODE=${MODE:-dry-run}
PLAN=${PLAN:-}
BACKUP_FILE=${BACKUP_FILE:-}
case $PSQL in sudo*) default_env=prod ;; *) default_env=dev ;; esac
ENV_NAME=${ENV_NAME:-$default_env}
STAMP=$(date +%Y%m%d-%H%M%S)

[ -n "$PSQL" ] || die "set PSQL"
read -ra PSQL_CMD <<<"$PSQL"
case $MODE in dry-run|apply) ;; *) die "MODE must be dry-run or apply" ;; esac
[ -r "$ROLES_CSV" ] || die "cannot read ROLES_CSV '$ROLES_CSV'"
[ "$(head -1 "$ROLES_CSV" | tr -d '\r')" = keycloak_id,username,role ] || die "$ROLES_CSV has an unexpected header"
[ "$(wc -l <"$ROLES_CSV")" -gt 1 ] || die "$ROLES_CSV has no users"
if [ "$MODE" = apply ]; then
  [[ $PLAN =~ ^[0-9a-f]{32}$ ]] || die "MODE=apply needs PLAN=<plan id from the reviewed dry run>"
  [ "$(head -c 5 "$BACKUP_FILE" 2>/dev/null)" = PGDMP ] || die "BACKUP_FILE '$BACKUP_FILE' is not a pg_dump -Fc file"
fi

umask 077
OUT_DIR=${OUT_DIR:-$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/role-output}
mkdir -p "$OUT_DIR" || die "cannot create $OUT_DIR"
OUT_DIR=$(cd "$OUT_DIR" && pwd) || die "cannot open the output folder"
[ -e "$OUT_DIR/.gitignore" ] || echo '*' >"$OUT_DIR/.gitignore"

run_sql() { "${PSQL_CMD[@]}" -X -q -v ON_ERROR_STOP=1 -P pager=off -P footer=off; }

# Temp tables only: the CSV, and the (user, role) pairs that are missing.
load_sql() {
  cat <<'SQL'
CREATE TEMP TABLE kc (keycloak_id text NOT NULL, username text, role text) ON COMMIT DROP;
COPY kc FROM STDIN (FORMAT csv, HEADER);
SQL
  tr -d '\r' <"$ROLES_CSV"
  cat <<'SQL'
\.
CREATE TEMP TABLE to_add ON COMMIT DROP AS
  SELECT DISTINCT u.id AS user_id, r.id AS role_id, u.email, r.name AS role
  FROM kc
  JOIN public.users u ON u.keycloak_id = kc.keycloak_id
  JOIN public.roles r ON r.name = kc.role
  WHERE NOT EXISTS (SELECT 1 FROM public.user_roles x WHERE x.user_id = u.id AND x.role_id = r.id);
CREATE TEMP VIEW plan AS
  SELECT count(*) AS n, md5(coalesce(string_agg(user_id || ':' || role_id, ',' ORDER BY user_id, role_id), '')) AS id
  FROM to_add;
SQL
}

report() {
  {
    echo "BEGIN;"
    load_sql
    cat <<'SQL'
SET TRANSACTION READ ONLY;
\echo
\echo === Totals
SELECT (SELECT count(DISTINCT keycloak_id) FROM kc) AS keycloak_users,
       (SELECT count(*) FROM public.users) AS db_users,
       (SELECT count(*) FROM public.users u WHERE EXISTS (SELECT 1 FROM kc WHERE kc.keycloak_id = u.keycloak_id)) AS linked_users,
       (SELECT count(*) FROM public.user_roles) AS user_roles_rows;
\echo === a) TO ADD: count per role
SELECT r.id, r.name AS role, count(t.user_id) AS to_add
FROM public.roles r LEFT JOIN to_add t ON t.role_id = r.id GROUP BY r.id, r.name ORDER BY r.id;
\echo === a) TO ADD: full list
SELECT email, role FROM to_add ORDER BY role_id, email;
\echo === b) ONLY IN DB, not in Keycloak (never removed by this script)
SELECT u.email, r.name AS db_only_role,
       coalesce((SELECT string_agg(kc.role, ' ' ORDER BY kc.role) FROM kc WHERE kc.keycloak_id = u.keycloak_id), '-') AS keycloak_roles,
       EXISTS (SELECT 1 FROM kc WHERE kc.keycloak_id = u.keycloak_id) AS in_keycloak
FROM public.user_roles x JOIN public.users u ON u.id = x.user_id JOIN public.roles r ON r.id = x.role_id
WHERE NOT EXISTS (SELECT 1 FROM kc WHERE kc.keycloak_id = u.keycloak_id AND kc.role = r.name)
ORDER BY r.id, u.email;
\echo === c) Keycloak users with no DB user (report only)
SELECT kc.username, coalesce(string_agg(kc.role, ' ' ORDER BY kc.role), '-') AS keycloak_roles,
       EXISTS (SELECT 1 FROM public.users u WHERE lower(u.email) = lower(kc.username)) AS same_email_in_db
FROM kc WHERE NOT EXISTS (SELECT 1 FROM public.users u WHERE u.keycloak_id = kc.keycloak_id)
GROUP BY kc.keycloak_id, kc.username ORDER BY kc.username;
\echo === c) DB users whose keycloak_id is not in Keycloak (report only)
SELECT u.id, u.email, u.enabled,
       EXISTS (SELECT 1 FROM kc WHERE lower(kc.username) = lower(u.email)) AS same_email_in_keycloak
FROM public.users u WHERE NOT EXISTS (SELECT 1 FROM kc WHERE kc.keycloak_id = u.keycloak_id) ORDER BY u.email;
\echo === d) Keycloak roles missing in the roles table (skipped)
SELECT kc.role, count(*) AS users FROM kc
WHERE kc.role IS NOT NULL AND NOT EXISTS (SELECT 1 FROM public.roles r WHERE r.name = kc.role) GROUP BY kc.role ORDER BY kc.role;
\echo === Result
SELECT n AS to_add_total, id AS plan_id FROM plan;
ROLLBACK;
SQL
  } | run_sql
}

echo "Environment: $ENV_NAME | mode: $MODE | roles file: $ROLES_CSV"

if [ "$MODE" = dry-run ]; then
  file=$OUT_DIR/sync-dry-run-$ENV_NAME-$STAMP.txt
  report | tee "$file" || die "the dry run failed; nothing was changed"
  echo "Report saved: $file"
  echo "DRY RUN: nothing was changed."
  exit 0
fi

# ---- apply: one transaction, rolled back on any mismatch -------------------
pairs=$OUT_DIR/sync-inserted-$ENV_NAME-$STAMP.csv
undo=$OUT_DIR/undo-role-sync-$ENV_NAME-$STAMP.sql
{
  echo "BEGIN;"
  echo "SET LOCAL lock_timeout = '10s';"
  echo "LOCK TABLE public.user_roles IN SHARE ROW EXCLUSIVE MODE;"
  load_sql
  cat <<SQL
DO \$\$ BEGIN
  IF (SELECT id FROM plan) <> '$PLAN' THEN
    RAISE EXCEPTION 'the rows to add differ from the reviewed plan; nothing was written';
  END IF;
END \$\$;
CREATE TEMP TABLE inserted (user_id bigint, role_id bigint) ON COMMIT DROP;
WITH ins AS (
  INSERT INTO public.user_roles (user_id, role_id)
  SELECT user_id, role_id FROM to_add
  ON CONFLICT DO NOTHING
  RETURNING user_id, role_id
) INSERT INTO inserted SELECT * FROM ins;
DO \$\$ BEGIN
  IF (SELECT count(*) FROM inserted) <> (SELECT n FROM plan) THEN
    RAISE EXCEPTION 'inserted row count differs from TO ADD; rolled back';
  END IF;
END \$\$;
COPY (SELECT user_id, role_id FROM inserted ORDER BY 1, 2) TO STDOUT (FORMAT csv);
COMMIT;
\echo COMMITTED
SQL
} | run_sql | tr -d '\r' >"$pairs"
status=$?
if [ $status -ne 0 ] || [ "$(tail -n 1 "$pairs")" != COMMITTED ]; then
  die "apply did not finish. An error above means it was rolled back; if the connection dropped, run the dry run to check. Partial output: $pairs"
fi
sed -i '$d' "$pairs"
count=$(wc -l <"$pairs")

{
  echo "-- Undo of the $ENV_NAME role sync $STAMP: deletes exactly the $((count)) inserted pairs."
  if [ "$count" -gt 0 ]; then
    echo "BEGIN;"
    echo "DELETE FROM public.user_roles x USING (VALUES"
    sed 's/.*/  (&)/; $!s/$/,/' "$pairs"
    echo ") AS v(user_id, role_id) WHERE x.user_id = v.user_id AND x.role_id = v.role_id;"
    echo "COMMIT;"
  fi
} >"$undo" || die "rows were inserted, but writing $undo failed; the pairs are in $pairs"

echo "INSERTED ROWS: $((count)) (equals TO ADD; committed)"
echo "Backup:         $BACKUP_FILE"
echo "Inserted pairs: $pairs"
echo "Undo SQL (not run): $undo"
echo
echo "Verifying: the dry run again, TO ADD must be 0"
out=$(report) || die "the verification query failed; the insert itself was committed"
echo "$out"
grep -qE '^ +0 \| d41d8cd98f00b204e9800998ecf8427e' <<<"$out" || die "TO ADD is not 0 after the apply"
echo "VERIFICATION OK: TO ADD is 0"
