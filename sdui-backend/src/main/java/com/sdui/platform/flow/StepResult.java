package com.sdui.platform.flow;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** B4: the stored result of one service task run. The id is journeyId:stepKey:inputHash. */
@Entity
@Table(name = "sdui_step_result")
public class StepResult {

    @Id
    @Column(name = "id", length = 255)
    private String id;

    @Column(name = "journey_id", nullable = false, length = 36)
    private String journeyId;

    @Column(name = "step_key", nullable = false, length = 100)
    private String stepKey;

    @Column(name = "input_hash", nullable = false, length = 64)
    private String inputHash;

    @Column(name = "result_json", nullable = false)
    private String resultJson;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected StepResult() {}

    public StepResult(String id, String journeyId, String stepKey, String inputHash, String resultJson) {
        this.id = id;
        this.journeyId = journeyId;
        this.stepKey = stepKey;
        this.inputHash = inputHash;
        this.resultJson = resultJson;
        this.createdAt = Instant.now();
    }

    public String getId() { return id; }
    public String getJourneyId() { return journeyId; }
    public String getStepKey() { return stepKey; }
    public String getInputHash() { return inputHash; }
    public String getResultJson() { return resultJson; }
    public Instant getCreatedAt() { return createdAt; }
}
