package com.sdui.platform.journey;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** Audit trail row: one per step, back, validation failure or completion. Contains no form data. */
@Entity
@Table(name = "sdui_journey_event")
public class JourneyEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "journey_id", nullable = false, length = 36)
    private String journeyId;

    @Column(name = "event_type", nullable = false, length = 32)
    private String eventType;

    @Column(name = "task_key", length = 100)
    private String taskKey;

    @Column(name = "detail", length = 500)
    private String detail;

    /** S13 (part): X-Request-Id of the request that caused this event. Null for events outside a request. */
    @Column(name = "correlation_id", length = 64)
    private String correlationId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected JourneyEvent() {}

    public JourneyEvent(String journeyId, String eventType, String taskKey, String detail) {
        this.journeyId = journeyId;
        this.eventType = eventType;
        this.taskKey = taskKey;
        this.detail = detail == null ? null : detail.substring(0, Math.min(detail.length(), 500));
        this.createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public String getJourneyId() { return journeyId; }
    public String getEventType() { return eventType; }
    public String getTaskKey() { return taskKey; }
    public String getDetail() { return detail; }
    public String getCorrelationId() { return correlationId; }
    public void setCorrelationId(String correlationId) { this.correlationId = correlationId; }
    public Instant getCreatedAt() { return createdAt; }
}
