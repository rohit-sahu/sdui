BASE=http://localhost:8080/api/v1
RESP=$(curl -s -X POST $BASE/journeys -H 'Content-Type: application/json' -d '{"productCode":"PERSONAL_LOAN"}')
JID=$(echo "$RESP" | jq -r .journey.id); TASK=$(echo "$RESP" | jq -r .screen.taskId); TOKEN=$(echo "$RESP" | jq -r .screen.stepToken)

printf '%%PDF-1.4 test' > /tmp/id.pdf
META=$(curl -s -F "file=@/tmp/id.pdf;type=application/pdf" -F documentType=ID_PROOF $BASE/journeys/$JID/documents)

# Rejection path: income 15000 should land on "rejected"
curl -s -X POST $BASE/journeys/$JID/steps/$TASK/submit \
  -H "X-Step-Token: $TOKEN" -H 'Content-Type: application/json' \
  -d "{\"actionId\":\"next\",\"data\":{
    \"applicant\":{\"fullName\":\"Asha Rao\",\"dob\":\"1990-05-10\",\"mobile\":\"9876543210\",\"pan\":\"ABCDE1234F\",
      \"address\":{\"country\":\"IN\",\"state\":\"KA\"},\"employmentType\":\"SALARIED\",\"companyName\":\"Acme\",\"monthlyIncome\":15000},
    \"loan\":{\"amount\":200000,\"tenure\":36},
    \"nominees\":[{\"name\":\"Ravi\",\"share\":100}],
    \"documents\":{\"idProof\":$META},
    \"consents\":{\"terms\":true}}}" | jq '.screen.screenId'