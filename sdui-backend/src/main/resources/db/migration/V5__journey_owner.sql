-- S1/S2: the OIDC subject of the user who started the journey.
-- Rows created before authentication existed keep NULL here. Nobody can open them (intended: their owner is unknown).
ALTER TABLE sdui_journey ADD COLUMN owner_sub VARCHAR(255);
CREATE INDEX idx_journey_owner ON sdui_journey (owner_sub);
