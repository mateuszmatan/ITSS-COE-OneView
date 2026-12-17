#!/usr/bin/env bash
set -euo pipefail

ONEVIEW_URL="${ONEVIEW_URL:-${PORTAL_URL:-http://localhost:8080}}"
ONEVIEW_URL="${ONEVIEW_URL%"${ONEVIEW_URL##*[!/]}"}"
PRODUCT_ID="${1:-}"
RANGE="${2:-30d}"

echo "== QM Metrics, all business services, $RANGE"
curl -sS --fail-with-body -G "$ONEVIEW_URL/api/qa/dashboard" --data-urlencode "range=$RANGE" \
  | jq 'if .detail then . else {range, source, linesOfBusiness, totals,
         businessServices: [.businessServices[] | {departmentId, name, lineOfBusiness,
                                                   applications: .totals.applications, status: .totals.status}]} end'

if [ -n "$PRODUCT_ID" ]; then
  echo "== QM Metrics, application $PRODUCT_ID, $RANGE"
  curl -sS --fail-with-body -G "$ONEVIEW_URL/api/qa/dashboard/applications/$PRODUCT_ID" \
      --data-urlencode "range=$RANGE" \
    | jq 'if .detail then . else {range, source, application, totals, targets, defectsBySeverity,
           panels: [.panels[] | {chart, category, embedUrl, dashboardUrl}]} end'
fi
