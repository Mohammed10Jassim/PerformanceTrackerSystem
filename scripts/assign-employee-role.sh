#!/usr/bin/env bash
#
# Give one client role to every user who has NO effective role on that client.
# Only ever ADDS that role. Needs an existing kcadm login inside the container
# (kcadm.sh config credentials ...); it never asks for or stores a password.
#
#   DOCKER=docker        MODE=dry-run bash scripts/assign-employee-role.sh
#   DOCKER="sudo docker" MODE=apply   bash scripts/assign-employee-role.sh
#
# Parameters (environment variables):
#   DOCKER            "docker" or "sudo docker"                (default: docker)
#   CONTAINER         Keycloak container                       (default: performance-keycloak)
#   REALM             target realm, never "master"             (default: rkt)
#   CLIENT            clientId that owns the role              (default: performance-tracker)
#   ROLE              client role to add                       (default: EMPLOYEE)
#   MODE              dry-run | apply | export                 (default: dry-run)
#                     export: change nothing, write every user's effective
#                     roles to keycloak-roles-*.csv (input of sync-user-roles.sh)
#   CHECK             effective: target users with no role at all on the client,
#                       counting roles from groups and default roles
#                     direct: target users without a DIRECT mapping of ROLE,
#                       whatever other roles they have          (default: effective)
#   ENV_NAME          label used in file names                 (default: dev, or prod with sudo)
#   INCLUDE_DISABLED  yes | no                                 (default: yes)
#   TARGETS_FILE      apply only: a reviewed targets-*.csv; users who are not
#                     in it are left alone                     (default: none)
#   JOBS              parallel role lookups, reads only        (default: 4)
#   OUT_DIR           where the CSV files go                   (default: role-output/ next to this script)

set -uo pipefail
export MSYS_NO_PATHCONV=1   # Git Bash: do not rewrite /opt/... ; no effect on Linux

DOCKER=${DOCKER:-docker}
CONTAINER=${CONTAINER:-performance-keycloak}
REALM=${REALM:-rkt}
CLIENT=${CLIENT:-performance-tracker}
ROLE=${ROLE:-EMPLOYEE}
MODE=${MODE:-dry-run}
CHECK=${CHECK:-effective}
INCLUDE_DISABLED=${INCLUDE_DISABLED:-yes}
TARGETS_FILE=${TARGETS_FILE:-}
JOBS=${JOBS:-4}
case $DOCKER in sudo*) default_env=prod ;; *) default_env=dev ;; esac
ENV_NAME=${ENV_NAME:-$default_env}

KCADM=/opt/keycloak/bin/kcadm.sh
PAGE=100
STAMP=$(date +%Y%m%d-%H%M%S)
read -ra DOCKER_CMD <<<"$DOCKER"

die()  { echo "ERROR: $*" >&2; exit 1; }
note() { echo "$*" >&2; }

# Fails if kcadm fails, so an error is never mistaken for an empty answer.
kc() { "${DOCKER_CMD[@]}" exec "$CONTAINER" "$KCADM" "$@" </dev/null | tr -d '\r'; }

csv() {  # one CSV line, quoting only the fields that need it
  local out="" f
  for f in "$@"; do
    case $f in *[,\"]*) f="\"${f//\"/\"\"}\"" ;; esac
    out+="${out:+,}$f"
  done
  printf '%s\n' "$out"
}

[ "$REALM" != master ] || die "refusing to touch the master realm"
case $MODE in dry-run|apply|export) ;; *) die "MODE must be dry-run, apply or export" ;; esac
case $CHECK in
  effective) lookup=/composite have_label="Already have a client role:    " miss_label="no client role" ;;
  direct)    lookup=           have_label="Already have $ROLE directly:" miss_label="no direct $ROLE" ;;
  *) die "CHECK must be effective or direct" ;;
esac
[ "$MODE" != export ] || [ "$CHECK" = effective ] || die "MODE=export needs CHECK=effective"
case $INCLUDE_DISABLED in yes|no) ;; *) die "INCLUDE_DISABLED must be yes or no" ;; esac
[[ $JOBS =~ ^[1-8]$ ]] || die "JOBS must be 1 to 8"

declare -A REVIEWED=()
if [ -n "$TARGETS_FILE" ]; then
  [ "$MODE" = apply ] || die "TARGETS_FILE is only used with MODE=apply"
  [ -r "$TARGETS_FILE" ] || die "cannot read TARGETS_FILE $TARGETS_FILE"
  while IFS=, read -r id _; do
    [ -z "$id" ] || [ "$id" = id ] || REVIEWED[$id]=1
  done < <(tr -d '\r' <"$TARGETS_FILE")
fi

# The CSVs hold names and emails, so keep them out of git and private.
umask 077
OUT_DIR=${OUT_DIR:-$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/role-output}
mkdir -p "$OUT_DIR" || die "cannot create $OUT_DIR"
OUT_DIR=$(cd "$OUT_DIR" && pwd) || die "cannot open the output folder"
[ -e "$OUT_DIR/.gitignore" ] || echo '*' >"$OUT_DIR/.gitignore"

TMP=$(mktemp -d) || die "cannot create a temporary folder"
APPLIED=
on_exit() { wait; rm -rf "$TMP"; [ -z "$APPLIED" ] || print_undo; }
trap on_exit EXIT
trap 'exit 130' INT TERM

# ---- 1. client id, 2. role ------------------------------------------------
cid=$(kc get clients -r "$REALM" -q "clientId=$CLIENT" --fields id --format csv --noquotes) \
  || die "cannot read clients. If the kcadm session is missing or expired, repeat the admin login."
[ "$(grep -c . <<<"$cid")" -eq 1 ] || die "expected exactly one client '$CLIENT' in realm '$REALM'"

found=$(kc get "clients/$cid/roles/$ROLE" -r "$REALM" --fields name --format csv --noquotes) \
  || die "role '$ROLE' not found on client '$CLIENT'"
[ "$found" = "$ROLE" ] || die "role lookup returned '$found', expected '$ROLE'"

# True if the user is no target. $1 = the role names found, one per line.
has_role() {
  if [ "$CHECK" = direct ]; then grep -qxF -- "$ROLE" <<<"$1"; else [ -n "${1//[[:space:]]/}" ]; fi
}

# ---- 3-5. read every user, find the targets (see CHECK) -------------------
# Sets: TOTAL SERVICE HAVE  and arrays T_ID T_NAME T_EMAIL T_ENABLED
scan() {
  local count offset=0 page line id rest name enabled email roles n=0 i j
  local -a ids=() names=() enableds=() emails=()
  local -A seen=()
  TOTAL=0 SERVICE=0 HAVE=0
  T_ID=() T_NAME=() T_EMAIL=() T_ENABLED=()
  : >"$TMP/export.csv"

  count=$(kc get users/count -r "$REALM") || die "cannot read the user count"
  count=${count//[[:space:]]/}
  [[ $count =~ ^[0-9]+$ ]] || die "unexpected user count: '$count'"

  while :; do
    page=$(kc get users -r "$REALM" --offset "$offset" --limit "$PAGE" \
             --fields id,username,enabled,email --format csv --noquotes) \
      || die "cannot read users at offset $offset"
    n=0
    while IFS= read -r line; do
      [ -n "$line" ] || continue
      # email comes last because it may be missing
      id=${line%%,*} rest=${line#*,}
      [[ $rest =~ ^(.+),(true|false)(,(.*))?$ ]] || die "cannot parse user line: $line"
      name=${BASH_REMATCH[1]} enabled=${BASH_REMATCH[2]} email=${BASH_REMATCH[4]:-}
      n=$((n + 1))
      [ -z "${seen[$id]:-}" ] || continue
      seen[$id]=1
      ids+=("$id") names+=("$name") enableds+=("$enabled") emails+=("$email")
    done <<<"$page"
    [ "$n" -gt 0 ] || break
    offset=$((offset + PAGE))
  done

  TOTAL=${#ids[@]}
  [ "$TOTAL" -eq "$count" ] || die "read $TOTAL distinct users but Keycloak counts $count; nothing was changed by this check"

  for ((i = 0; i < TOTAL; i++)); do
    if [ $((i % JOBS)) -eq 0 ]; then   # look up the next JOBS users at once
      [ $((i % (JOBS * 10))) -ne 0 ] || note "  checking roles: $i / $TOTAL"
      local -a pids=()
      for ((j = i; j < i + JOBS && j < TOTAL; j++)); do
        case ${names[j]} in service-account-*) continue ;; esac
        kc get "users/${ids[j]}/role-mappings/clients/$cid$lookup" -r "$REALM" \
          --fields name --format csv --noquotes >"$TMP/roles.$j" 2>/dev/null &
        pids[j]=$!
      done
      # Parallel kcadm calls can collide while refreshing the login token, so
      # retry failed lookups one by one. A second failure stops the script.
      local -a retry=()
      for j in ${pids[@]+"${!pids[@]}"}; do wait "${pids[j]}" || retry+=("$j"); done
      for j in ${retry[@]+"${retry[@]}"}; do
        kc get "users/${ids[j]}/role-mappings/clients/$cid$lookup" -r "$REALM" \
          --fields name --format csv --noquotes >"$TMP/roles.$j" \
          || die "cannot read roles of ${names[j]} (${ids[j]})"
      done
    fi
    case ${names[i]} in service-account-*) SERVICE=$((SERVICE + 1)); continue ;; esac
    roles=$(<"$TMP/roles.$i") || die "cannot read the role lookup of ${names[i]}"
    # one line per role; a user without roles gets one line with an empty role
    while IFS= read -r line; do
      [ -z "$line" ] && [ -n "${roles//[[:space:]]/}" ] && continue
      csv "${ids[i]}" "${names[i]}" "$line" >>"$TMP/export.csv"
    done <<<"$roles"
    if has_role "$roles"; then
      HAVE=$((HAVE + 1))
    else
      T_ID+=("${ids[i]}") T_NAME+=("${names[i]}") T_EMAIL+=("${emails[i]}") T_ENABLED+=("${enableds[i]}")
    fi
  done
  note "  checking roles: $TOTAL / $TOTAL"
}

echo "Environment: $ENV_NAME | container: $CONTAINER | realm: $REALM | client: $CLIENT | role: $ROLE | mode: $MODE | check: $CHECK"
scan

en=0 dis=0
for e in ${T_ENABLED[@]+"${T_ENABLED[@]}"}; do
  if [ "$e" = true ]; then en=$((en + 1)); else dis=$((dis + 1)); fi
done
echo
echo "Total users:                    $TOTAL"
echo "Service accounts skipped:       $SERVICE"
echo "$have_label $HAVE"
echo "TARGETS ($miss_label): ${#T_ID[@]}  (enabled: $en, disabled: $dis)"

if [ "$MODE" = export ]; then
  file=$OUT_DIR/keycloak-roles-$ENV_NAME-$STAMP.csv
  { echo "keycloak_id,username,role"; cat "$TMP/export.csv"; } >"$file" || die "cannot write $file"
  echo
  echo "Users per role (empty = no role):"
  tail -n +2 "$file" | sed 's/.*,//' | sort | uniq -c
  echo "Keycloak roles file: $file"
  echo "EXPORT: nothing was changed."
  exit 0
fi

# ---- 6. dry run -----------------------------------------------------------
if [ "$MODE" = dry-run ]; then
  file=$OUT_DIR/targets-$ENV_NAME-$STAMP.csv
  {
    echo "id,username,email,enabled"
    for ((i = 0; i < ${#T_ID[@]}; i++)); do
      csv "${T_ID[i]}" "${T_NAME[i]}" "${T_EMAIL[i]}" "${T_ENABLED[i]}"
    done
  } >"$file" || die "cannot write $file"
  echo
  cat "$file"
  echo
  echo "Target list: $file"
  echo "DRY RUN: nothing was changed."
  exit 0
fi

# ---- 7. apply -------------------------------------------------------------
# Called by on_exit, so an interrupted run still shows how to undo it.
print_undo() {
  echo
  echo "Result file: $APPLIED"
  grep -q ',ADDED$' "$APPLIED" || { echo "No role was added, so there is nothing to undo."; return; }
  echo "UNDO (not run; use bash or Git Bash). Removes $ROLE only from users marked ADDED:"
  echo "  grep ',ADDED\$' '$APPLIED' | cut -d, -f1 | while read -r uid; do MSYS_NO_PATHCONV=1 $DOCKER exec $CONTAINER $KCADM remove-roles -r '$REALM' --uid \"\$uid\" --cclientid '$CLIENT' --rolename '$ROLE' </dev/null && echo \"removed \$uid\"; done"
}
file=$OUT_DIR/applied-$ENV_NAME-$STAMP.csv
echo "id,username,result" >"$file" || die "cannot write $file; nothing was changed"
APPLIED=$file

declare -A EXPECTED_LEFT=()
added=0 skipped=0
failed=()
echo
for ((i = 0; i < ${#T_ID[@]}; i++)); do
  id=${T_ID[i]} name=${T_NAME[i]}
  if [ "$INCLUDE_DISABLED" = no ] && [ "${T_ENABLED[i]}" != true ]; then
    echo "SKIPPED (disabled)            $name"; EXPECTED_LEFT[$id]=1; skipped=$((skipped + 1)); continue
  fi
  if [ -n "$TARGETS_FILE" ] && [ -z "${REVIEWED[$id]:-}" ]; then
    echo "SKIPPED (not in TARGETS_FILE) $name"; EXPECTED_LEFT[$id]=1; skipped=$((skipped + 1)); continue
  fi
  if kc add-roles -r "$REALM" --uid "$id" --cclientid "$CLIENT" --rolename "$ROLE"; then
    csv "$id" "$name" ADDED >>"$APPLIED"; echo "ADDED   $name"; added=$((added + 1))
  else
    csv "$id" "$name" FAILED >>"$APPLIED"; echo "FAILED  $name"; failed+=("$name ($id)"); EXPECTED_LEFT[$id]=1
  fi
done
echo
echo "Added: $added | failed: ${#failed[@]} | skipped: $skipped"
for f in ${failed[@]+"${failed[@]}"}; do echo "  FAILED: $f"; done

# ---- 8. verify ------------------------------------------------------------
echo
echo "Verifying..."
scan
unexpected=0
echo "Users still with $miss_label: ${#T_ID[@]}"
for ((i = 0; i < ${#T_ID[@]}; i++)); do
  if [ -n "${EXPECTED_LEFT[${T_ID[i]}]:-}" ]; then
    echo "  ${T_NAME[i]} (failed or skipped above)"
  else
    echo "  ${T_NAME[i]} (UNEXPECTED)"; unexpected=$((unexpected + 1))
  fi
done
[ "${#failed[@]}" -eq 0 ] && [ "$unexpected" -eq 0 ] || exit 1
echo "VERIFICATION OK"
