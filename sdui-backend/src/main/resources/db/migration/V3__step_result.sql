-- B4: result of a service task, keyed by journey, task and a hash of its input.
CREATE TABLE sdui_step_result (
  id          VARCHAR(255) PRIMARY KEY,
  journey_id  VARCHAR(36)  NOT NULL,
  step_key    VARCHAR(100) NOT NULL,
  input_hash  VARCHAR(64)  NOT NULL,
  result_json TEXT         NOT NULL,
  created_at  TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX idx_step_result_journey ON sdui_step_result (journey_id);
