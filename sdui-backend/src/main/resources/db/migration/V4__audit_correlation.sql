-- S13 (part): the request correlation id on each audit row, so a log line can be matched to what the journey did.
ALTER TABLE sdui_journey_event ADD COLUMN correlation_id VARCHAR(64);
