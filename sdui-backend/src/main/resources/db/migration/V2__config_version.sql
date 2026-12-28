-- B1: every journey is stamped with the hash of the screen configuration it started with.
ALTER TABLE sdui_journey ADD COLUMN config_version VARCHAR(64);

-- Immutable, content-hashed snapshots of the screen configuration. Rows are never updated.
CREATE TABLE sdui_config_bundle (
  hash         VARCHAR(64) PRIMARY KEY,
  content_json TEXT        NOT NULL,
  created_at   TIMESTAMP WITH TIME ZONE NOT NULL
);
