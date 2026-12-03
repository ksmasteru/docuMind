#!/usr/bin/env bash
# Creates one form from its JSON file (forms/quality/*.json, forms/workshop/*.json, forms/hse/*.json) on a running backend:
# signs in, posts the file to /api/v1/forms/, and says what happened. For a local stack, or to add a single form
# to a server without running scripts/init-server.sh again.
#
#   ./scripts/create-form.sh forms/workshop/RASSN-02_rapport_assemblage_pompe.json
#   ./scripts/create-form.sh <form.json> http://localhost:8080        (the default address)
#
# It asks for the email and password of an account of the app (an admin is best). Without questions:
#   FORM_EMAIL=… FORM_PASSWORD=… ./scripts/create-form.sh <form.json>
# Safe to run again: a form whose title is already active is left as it is.

set -euo pipefail

FORM=${1:?usage: $0 <form.json> [base-url]}
BASE_URL=${2:-http://localhost:8080}
[ -f "$FORM" ] || { echo "no such file: $FORM" >&2; exit 1; }

json_str() {
  printf '"%s"' "$(printf '%s' "$1" | sed -e 's/\\/\\\\/g' -e 's/"/\\"/g')"
}

EMAIL=${FORM_EMAIL:-}
PASSWORD=${FORM_PASSWORD:-}
[ -n "$EMAIL" ] || read -r -p "email: " EMAIL
[ -n "$PASSWORD" ] || { read -r -s -p "mot de passe: " PASSWORD; echo; }

OUT=$(mktemp)
trap 'rm -f "$OUT"' EXIT

# 1. sign in
HTTP=$(curl -sS -o "$OUT" -w '%{http_code}' -X POST -H 'Content-Type: application/json' \
  --data-binary "{\"email\":$(json_str "$EMAIL"),\"password\":$(json_str "$PASSWORD")}" \
  "$BASE_URL/api/auth/login" 2>/dev/null) || HTTP=000
case "$HTTP" in
  200) ;;
  000) echo "✗ no backend answers at $BASE_URL (is the stack running?)" >&2; exit 1 ;;
  *)   echo "✗ sign-in refused (HTTP $HTTP): wrong email or password? $(cat "$OUT")" >&2; exit 1 ;;
esac
TOKEN=$(sed -n 's/.*"accessToken":"\([^"]*\)".*/\1/p' "$OUT")
[ -n "$TOKEN" ] || { echo "✗ signed in, but no token in the answer: $(cat "$OUT")" >&2; exit 1; }
echo "✓ signed in as $EMAIL"

# 2. create the form
HTTP=$(curl -sS -o "$OUT" -w '%{http_code}' -X POST -H 'Content-Type: application/json' \
  -H "Authorization: Bearer $TOKEN" --data-binary "@$FORM" "$BASE_URL/api/v1/forms/" 2>/dev/null) || HTTP=000
case "$HTTP" in
  201) echo "✓ form created: $(basename "$FORM") $(cat "$OUT")" ;;
  409) echo "• $(basename "$FORM"): an active form already has this title, left as it is" ;;
  *)   echo "✗ $(basename "$FORM") refused (HTTP $HTTP): $(cat "$OUT")" >&2; exit 1 ;;
esac
