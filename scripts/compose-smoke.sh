#!/usr/bin/env bash
# After `docker compose up`: signs in through the web container, reports a claim and waits for it in Insights.
# Reads the demo passwords from .env. Needs curl and jq.
set -euo pipefail
cd "$(dirname "$0")/.."
web=http://localhost:8080
pw() { grep "^PROMISE_DEMO_PASSWORD_$1=" .env | cut -d= -f2-; }

echo "Waiting for both services behind the web container..."
for i in $(seq 1 90); do
  code=$(curl -s -o /dev/null -w '%{http_code}' -X POST "$web/api/auth/login" -H 'Content-Type: application/json' -d '{"username":"x","password":"x"}' || true)
  [ "$code" = 401 ] && break
  sleep 2
done
[ "$code" = 401 ] || { echo "claims-core never answered through nginx (last code $code)"; exit 1; }

token() { curl -sf -X POST "$web/api/auth/login" -H 'Content-Type: application/json' -d "{\"username\":\"$1\",\"password\":\"$(pw "${1^^}")\"}" | jq -r .accessToken; }
aina=$(token aina); mei=$(token mei)

claim=$(curl -sf -X POST "$web/api/claims" -H "Authorization: Bearer $aina" -H 'Content-Type: application/json' \
  -H "Idempotency-Key: $(cat /proc/sys/kernel/random/uuid)" \
  -d "{\"policyId\":\"00000000-0000-0000-0000-000000000065\",\"incidentDate\":\"$(date -u -d yesterday +%F)\",\"location\":\"Jalan Test\",\"description\":\"Rear bumper hit at a junction\"}")
echo "PASS reported $(echo "$claim" | jq -r .claimNumber), promises: $(echo "$claim" | jq -c '[.promises[].type]')"

for i in $(seq 1 60); do
  exposure=$(curl -sf "$web/api/insights/exposure" -H "Authorization: Bearer $mei" | jq -r '[.rows[] | select(.line=="MOTOR" and .currency=="MYR") | .exposure][0] // "0"')
  [ "$exposure" != 0 ] && [ "$exposure" != null ] && { echo "PASS Insights shows MYR motor exposure $exposure"; exit 0; }
  sleep 2
done
echo "Insights never showed the claim"; exit 1
