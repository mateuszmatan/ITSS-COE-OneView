#!/usr/bin/env bash
set -euo pipefail

ONEVIEW_URL="${ONEVIEW_URL:-${PORTAL_URL:-http://localhost:8080}}"
ONEVIEW_URL="${ONEVIEW_URL%"${ONEVIEW_URL##*[!/]}"}"
EMAIL="${1:?usage: agile-view-as.sh EMAIL [PRODUCT_ID]}"
PRODUCT_ID="${2:-}"

echo "== Agile COE as $EMAIL"
curl -sS --fail-with-body -H "X-OneView-View-As: $EMAIL" "$ONEVIEW_URL/api/agile/access" \
  | jq 'if .detail then . else {viewingAs, administrator, executive, configure,
         roles: [.roles[] | {role, pillar, departmentName, productName}]} end'

if [ -n "$PRODUCT_ID" ]; then
  echo "== Product $PRODUCT_ID as $EMAIL"
  curl -sS --fail-with-body -H "X-OneView-View-As: $EMAIL" "$ONEVIEW_URL/api/agile/products/$PRODUCT_ID" \
    | jq 'if .detail then . else {product: .product.name, status, permissions} end'
fi
