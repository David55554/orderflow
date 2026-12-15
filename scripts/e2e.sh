#!/usr/bin/env bash
# End-to-end test: runs every scenario against the real services, Kafka and Postgres.
# Needs:  docker compose up -d   and   scripts/start-services.sh
set -uo pipefail

ORDERS=http://localhost:8081
INVENTORY=http://localhost:8082
PAYMENTS=http://localhost:8083
NOTIFICATIONS=http://localhost:8084
KAFKA=orderflow-kafka
BROKER=localhost:29092

for port in 8081 8082 8083 8084; do
  curl -sf "http://localhost:$port/actuator/health" > /dev/null || { echo "Service on :$port is not running. Run scripts/start-services.sh first."; exit 1; }
done

pass=0; fail=0
check() {  # check "<name>" "<expected>" "<actual>"
  if [ "$2" = "$3" ]; then echo "  PASS  $1"; pass=$((pass+1));
  else echo "  FAIL  $1 (expected '$2', got '$3')"; fail=$((fail+1)); fi
}
place() {  # place <sku> <quantity> -> prints the new order id
  curl -sf -X POST "$ORDERS/orders" -H 'content-type: application/json' \
    -d "{\"sku\":\"$1\",\"quantity\":$2,\"customerEmail\":\"test@example.com\"}" | jq -r .id
}
wait_final() {  # wait_final <orderId> -> prints the final status
  local s
  for _ in $(seq 1 30); do
    s=$(curl -sf "$ORDERS/orders/$1" | jq -r .status)
    [ "$s" != "PENDING" ] && break
    sleep 1
  done
  echo "$s"
}
stock()         { curl -sf "$INVENTORY/products" | jq -r ".[] | select(.sku==\"$1\") | .available"; }
payments_for()  { curl -sf "$PAYMENTS/payments" | jq -r "[.[] | select(.orderId==\"$1\")] | length"; }
payment_status(){ curl -sf "$PAYMENTS/payments" | jq -r "[.[] | select(.orderId==\"$1\")][0].status"; }
reservation()   { curl -sf "$INVENTORY/reservations" | jq -r ".[] | select(.orderId==\"$1\") | .status"; }
notified()      { curl -sf "$NOTIFICATIONS/notifications" | jq -r "[.[] | select(.orderId==\"$1\")] | length"; }
read_topic()    { docker exec "$KAFKA" kafka-console-consumer --bootstrap-server "$BROKER" --topic "$1" \
                    --from-beginning --timeout-ms 5000 --property print.key=true --property key.separator='|' 2>/dev/null; }
produce()       { docker exec -i "$KAFKA" kafka-console-producer --bootstrap-server "$BROKER" --topic "$1" \
                    --property parse.key=true --property key.separator='|' > /dev/null 2>&1; }

echo "1. Successful order"
before=$(stock HEADPHONES)
id=$(place HEADPHONES 2)
check "order is CONFIRMED" CONFIRMED "$(wait_final "$id")"
check "customer charged once" "1 CHARGED" "$(payments_for "$id") $(payment_status "$id")"
check "stock went down by 2" "$((before-2))" "$(stock HEADPHONES)"
sleep 2; check "customer notified" 1 "$(notified "$id")"
happy=$id

echo "2. Payment fails, saga puts the stock back"
before=$(stock LAPTOP)
id=$(place LAPTOP 2)   # \$1800 is over the \$1000 card limit
check "order is FAILED" FAILED "$(wait_final "$id")"
check "payment declined" DECLINED "$(payment_status "$id")"
sleep 3
check "reservation RELEASED" RELEASED "$(reservation "$id")"
check "laptop stock back to $before" "$before" "$(stock LAPTOP)"
check "customer notified" 1 "$(notified "$id")"

echo "3. Out of stock"
left=$(stock KEYBOARD)
id=$(place KEYBOARD $((left+1)))
check "order is REJECTED" REJECTED "$(wait_final "$id")"
check "no payment attempted" 0 "$(payments_for "$id")"
check "keyboard stock unchanged" "$left" "$(stock KEYBOARD)"

echo "4. Kafka delivers the same message twice"
msg=$(read_topic inventory.reserved | grep -F "$happy|" | head -1)
check "found order 1's inventory.reserved message" yes "$([ -n "$msg" ] && echo yes || echo no)"
echo "$msg" | produce inventory.reserved
echo "$msg" | produce inventory.reserved
sleep 5
check "customer still charged only once" 1 "$(payments_for "$happy")"

echo "5. Malformed message goes to the dead-letter topic"
marker="broken-message-$(date +%s)"
echo "bad-key|{\"eventId\":\"$marker\", this is not valid json" | produce order.created
found=no
for _ in $(seq 1 15); do
  read_topic order.created.DLT | grep -qF "$marker" && { found=yes; break; }
  sleep 2
done
check "message moved to order.created.DLT after 3 attempts" yes "$found"
check "inventory-service gave up after 3 attempts" yes \
  "$(grep -q 'Giving up on order.created after 3 attempts' logs/inventory-service.log && echo yes || echo no)"
echo
echo "$pass passed, $fail failed"
[ "$fail" -eq 0 ]
