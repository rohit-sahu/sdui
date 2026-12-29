package com.sdui.platform.journey;

import com.sdui.platform.vault.EncryptedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;

@Entity
@Table(name = "sdui_journey")
public class JourneyEntity {

    @Id
    @Column(name = "id", length = 36)
    private String id;

    @Column(name = "product_code", nullable = false, length = 64)
    private String productCode;

    @Column(name = "channel", nullable = false, length = 32)
    private String channel;

    @Column(name = "locale", length = 16)
    private String locale;

    @Column(name = "process_instance_id", length = 64)
    private String processInstanceId;

    @Column(name = "status", nullable = false, length = 16)
    private String status;

    @Column(name = "data_json", nullable = false)
    @Convert(converter = EncryptedStringConverter.class)   // S5: personal data is encrypted at rest when Vault is enabled
    private String dataJson;

    @Column(name = "history_json", nullable = false)
    private String historyJson;

    /** B1: hash of the screen configuration bundle this journey started with. Null for journeys created before V2. */
    @Column(name = "config_version", length = 64)
    private String configVersion;

    /** S1/S2: the OIDC subject (sub claim) of the user who started this journey. Null for journeys from before authentication existed: nobody can open those. */
    @Column(name = "owner_sub", length = 255)
    private String ownerSub;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected JourneyEntity() {}

    public JourneyEntity(String id, String productCode, String channel, String locale) {
        this.id = id;
        this.productCode = productCode;
        this.channel = channel;
        this.locale = locale;
        this.status = "ACTIVE";
        this.dataJson = "{}";
        this.historyJson = "[]";
        this.createdAt = Instant.now();
        this.updatedAt = this.createdAt;
    }

    public String getId() { return id; }
    public String getProductCode() { return productCode; }
    public String getChannel() { return channel; }
    public String getLocale() { return locale; }
    public String getProcessInstanceId() { return processInstanceId; }
    public void setProcessInstanceId(String processInstanceId) { this.processInstanceId = processInstanceId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; this.updatedAt = Instant.now(); }
    public String getDataJson() { return dataJson; }
    public void setDataJson(String dataJson) { this.dataJson = dataJson; this.updatedAt = Instant.now(); }
    public String getHistoryJson() { return historyJson; }
    public void setHistoryJson(String historyJson) { this.historyJson = historyJson; this.updatedAt = Instant.now(); }
    public String getConfigVersion() { return configVersion; }
    public void setConfigVersion(String configVersion) { this.configVersion = configVersion; }
    public String getOwnerSub() { return ownerSub; }
    public void setOwnerSub(String ownerSub) { this.ownerSub = ownerSub; }
}
