#!/usr/bin/env bash
set -uo pipefail

GW="${GW:-https://localhost:8445}"
TOKEN=""

gql() {
  if [ -n "$TOKEN" ]; then
    jq -n --arg q "$1" '{query:$q}' | curl -sk -X POST "$GW/graphql" \
      -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' -d @-
  else
    jq -n --arg q "$1" '{query:$q}' | curl -sk -X POST "$GW/graphql" \
      -H 'Content-Type: application/json' -d @-
  fi
}

TOKEN=$(gql 'mutation { login(email:"admin@finflow.local", password:"Admin123!") { token } }' | jq -r '.data.login.token')
[ -z "$TOKEN" ] || [ "$TOKEN" = "null" ] && { echo "ВХОД НЕ УДАЛСЯ"; exit 1; }
echo "вход выполнен"

COMPANY=$(gql '{ companies { id } }' | jq -r '.data.companies[0].id')
ACCOUNT=$(gql "{ accounts(companyId:\"$COMPANY\") { id accountName balance } }" | tee /dev/stderr | jq -r '.data.accounts[0].id')
echo "company=$COMPANY account=$ACCOUNT"

echo "--- малая заявка (должна согласоваться)"
REQ1=$(gql "mutation { createPaymentRequest(input:{accountId:\"$ACCOUNT\", companyId:\"$COMPANY\", title:\"Тест малая\", amount:100, date:\"2026-12-20\"}) { id } }" | jq -r '.data.createPaymentRequest.id')
gql "mutation { approvePaymentRequest(id:\"$REQ1\") { success message } }" | jq .

echo "--- большая заявка (должна быть отклонена проверкой остатка)"
REQ2=$(gql "mutation { createPaymentRequest(input:{accountId:\"$ACCOUNT\", companyId:\"$COMPANY\", title:\"Тест большая\", amount:99999999, date:\"2026-12-25\"}) { id } }" | jq -r '.data.createPaymentRequest.id')
gql "mutation { approvePaymentRequest(id:\"$REQ2\") { success message } }" | jq .

docker exec finflow-postgres psql -U postgres -d finance_db -c \
  "select r.title, r.status as request_status, p.status as payment_status, p.payment_request_id is not null as linked
   from payment_requests r left join payment_calendar p on p.payment_request_id = r.id order by r.id desc limit 5"