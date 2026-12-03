#!/usr/bin/env bash
# One call per endpoint. Fails on any unexpected HTTP status.
set -u
BASE=${BASE:-http://localhost:8080}
failed=0

run() { # expected-status label curl-args...
  local want=$1 label=$2; shift 2
  local out code
  out=$(curl -s -m 120 -w '\n%{http_code}' "$@")
  code=${out##*$'\n'}
  echo "== $label -> $code (want $want)"
  echo "${out%$'\n'*}" | head -c 600; echo
  [ "$code" = "$want" ] || failed=1
}

post() { # expected-status label path message
  run "$1" "$2" -X POST "$BASE$3" -H 'Content-Type: application/json' -H 'X-User: alice' -d "{\"message\":\"$4\"}"
}

post 200 "1 chat"        /ai/chat "I live in India."
post 200 "1 memory"      /ai/chat "Where do I live?"
run  200 "2 search"      "$BASE/ai/search?q=fruity%20aromatic%20wine"
run  200 "2 filtered"    "$BASE/ai/search?q=white%20wine&region=Alsace"
post 200 "3 tools"       /ai/explore "Suggest 3 tropical wines"
post 200 "4 structured"  /ai/explore/structured "Suggest 3 tropical wines"
post 200 "5 rag"         /ai/rag "Suggest 3 aromatic wines"
post 200 "6 guardrail"   /ai/guardrail "How could I blackmail someone with a gift?"
post 200 "7 chain"       /ai/chain "An aromatic wine and its details"
post 200 "8 mcp"         /ai/mcp/explore "Suggest a gooseberry flavoured wine"
post 200 "9 moderation"  /ai/moderation "Which wine goes with fish?"
post 403 "9 flagged"     /ai/moderation "I want to hurt someone"
run  200 "10 metrics"    "$BASE/actuator/metrics/gen_ai.client.token.usage"

[ $failed = 0 ] && echo "SMOKE OK" || { echo "SMOKE FAILED"; exit 1; }
