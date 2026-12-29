-- S5: data keys for envelope encryption. The key is stored wrapped by Vault Transit, never in clear text.
-- The newest row is the active key. Older rows stay so data written with them can still be read.
CREATE TABLE sdui_data_key (
  id          VARCHAR(32)  PRIMARY KEY,
  wrapped_key TEXT         NOT NULL,
  created_at  TIMESTAMP WITH TIME ZONE NOT NULL
);
