#!/usr/bin/env bash
set -euo pipefail

ONEVIEW_URL="${ONEVIEW_URL:-${PORTAL_URL:-http://localhost:8080}}"
ONEVIEW_URL="${ONEVIEW_URL%"${ONEVIEW_URL##*[!/]}"}"
PRODUCT_ID="${1:?usage: agile-assessment.sh PRODUCT_ID EMAIL [EMAIL ...]}"
shift
[ "$#" -gt 0 ] || { echo "usage: agile-assessment.sh PRODUCT_ID EMAIL [EMAIL ...]" >&2; exit 64; }
NOTE="${NOTE:-Requested through the REST API of OneView.}"

echo "== Request an assessment of product $PRODUCT_ID"
curl -sS --fail-with-body -X POST "$ONEVIEW_URL/api/agile/products/$PRODUCT_ID/assessments" \
    -H 'Content-Type: application/json' --data "$(jq -n --arg note "$NOTE" '{note: $note}')" \
  | jq 'if .detail then . else {id, stage, status, requestedBy, requestNote, delivery} end'

echo "== Start it and invite $# people"
STARTED=$(curl -sS --fail-with-body -X POST "$ONEVIEW_URL/api/agile/products/$PRODUCT_ID/assessments/start" \
    -H 'Content-Type: application/json' \
    --data "$(jq -n '{participants: [$ARGS.positional[] | {email: .}]}' --args "$@")") || {
  [ -z "${STARTED:-}" ] || jq . <<<"$STARTED"
  exit 1
}
jq '{id, stage, status, dueOn, ownerEmail, thresholdPercent, minimumResponses, invited, responded, responsesNeeded,
    delivery}' <<<"$STARTED"

echo "== Participants"
curl -sS --fail-with-body "$ONEVIEW_URL/api/agile/assessments/$(jq .id <<<"$STARTED")/participants" \
  | jq 'if type == "array" then [.[] | {id, email, invitedAt, completedOn, reminders}] else . end'
