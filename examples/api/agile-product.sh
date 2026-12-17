#!/usr/bin/env bash
set -euo pipefail

ONEVIEW_URL="${ONEVIEW_URL:-${PORTAL_URL:-http://localhost:8080}}"
ONEVIEW_URL="${ONEVIEW_URL%"${ONEVIEW_URL##*[!/]}"}"
PRODUCT_ID="${1:?usage: agile-product.sh PRODUCT_ID}"

PAGE=$(curl -sS --fail-with-body "$ONEVIEW_URL/api/agile/products/$PRODUCT_ID") || {
  [ -z "${PAGE:-}" ] || jq . <<<"$PAGE"
  exit 1
}

echo "== Agile COE, product $PRODUCT_ID"
jq '{product: (.product | {name, code, apolloId, departmentName, pillar, enabled, teamName, coach}), status,
     current: (.current | if . == null then null else {id, stage, status, dueOn, thresholdPercent,
               minimumResponses, invited, responded, participationRate, responsesNeeded, resultsVisible,
               overallScore, overallLabel} end),
     history: [.history[] | {id, stage, status, requestedAt, completedAt, validUntil}],
     nextAssessmentDueOn, permissions}' <<<"$PAGE"

ASSESSMENT_ID=$(jq -r 'if .current.resultsVisible == true then .current.id else empty end' <<<"$PAGE")
if [ -n "$ASSESSMENT_ID" ]; then
  echo "== Maturity results of assessment $ASSESSMENT_ID"
  curl -sS --fail-with-body "$ONEVIEW_URL/api/agile/assessments/$ASSESSMENT_ID/results" \
    | jq 'if .detail then . else {preliminary, responses, invited, overall, overallLabel, satisfaction, uncertainPercent,
           categories: [.categories[] | {code, name, average, label}], previous} end'
fi
