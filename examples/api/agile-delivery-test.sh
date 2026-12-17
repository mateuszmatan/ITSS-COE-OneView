#!/usr/bin/env bash
set -euo pipefail

ONEVIEW_URL="${ONEVIEW_URL:-${PORTAL_URL:-http://localhost:8080}}"
ONEVIEW_URL="${ONEVIEW_URL%"${ONEVIEW_URL##*[!/]}"}"
RECIPIENT="${1:?usage: agile-delivery-test.sh RECIPIENT_EMAIL}"

curl -sS --fail-with-body -X POST "$ONEVIEW_URL/api/agile/settings/delivery-test" \
    -H 'Content-Type: application/json' --data "$(jq -n --arg recipient "$RECIPIENT" '{recipient: $recipient}')" \
  | jq .
