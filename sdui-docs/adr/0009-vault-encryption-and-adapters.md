# ADR-0009: Vault for keys, encryption at rest, replaceable adapters

Status: Proposed (implemented, unverified). Gaps: S5, S8; part of S4, B11, S14, O1, O13.

## Decisions
- Step-token keys (S8): a token is kid.payload.signature. Keys live in Vault KV (secret/sdui/step-token-keys: active, key_KID).
  The backend signs with the active key, verifies with any listed key and reloads the list every 5 minutes.
  Rotation: ./start.sh ENV rotate-step-key.
- Data at rest (S5): sdui_journey.data_json is encrypted with AES-GCM. The data key is created by Vault Transit, stored wrapped
  in sdui_data_key and unwrapped once into memory. Stored form: enc:v1:KEYID:base64url(iv+ciphertext).
  Text without the prefix is read as legacy plain text.
- Access: the backend logs in with AppRole. Its policy allows reading the step keys, and datakey and decrypt on one Transit key.
- Adapters (D-2 D, D-4 C, D-6): DocumentStore, CreditBureauPort and OtpProvider have local-disk and mock adapters, selected by
  sdui.documents.store, sdui.credit-bureau.adapter and sdui.otp.provider. Stage and prod refuse placeholder adapters unless
  SDUI_ALLOW_MOCK_ADAPTERS=true.

## Consequences
- A Vault outage after start does not stop the application. A start without Vault fails in stage and prod and runs unencrypted in development.
- Losing the Vault data or the Transit key makes the encrypted data unreadable. Back up Vault (Raft snapshots) and keep the unseal keys safe.
- Step tokens issued before this change fail once. The client gets 409 and reloads the step.
- Not built: data key rotation, re-encrypting old rows (S16), encrypting uploaded files, tying a ciphertext to its row (no AAD).
- The OTP step is not part of the journey yet.
