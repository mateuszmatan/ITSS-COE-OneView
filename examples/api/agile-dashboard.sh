#!/usr/bin/env bash
set -euo pipefail

ONEVIEW_URL="${ONEVIEW_URL:-${PORTAL_URL:-http://localhost:8080}}"
ONEVIEW_URL="${ONEVIEW_URL%"${ONEVIEW_URL##*[!/]}"}"
PERIOD="${1:-LATEST}"

echo "== Agile COE, all departments, $PERIOD"
curl -sS --fail-with-body -G "$ONEVIEW_URL/api/agile/dashboard" --data-urlencode "period=$PERIOD" \
  | jq 'if .detail then . else {period, periods: [.periods[].key], pillars, totals, statusDistribution,
         categories: [.categories[] | {code, name, average}],
         departments: [.departments[] | {departmentId, name, pillar, products: .totals.products,
                                         averageMaturity: .totals.averageMaturity,
                                         maturityLabel: .totals.maturityLabel}]} end'
