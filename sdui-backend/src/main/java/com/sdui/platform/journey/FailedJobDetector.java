package com.sdui.platform.journey;

import org.flowable.engine.ManagementService;
import org.springframework.stereotype.Component;

/**
 * B5/B7: an async job that ran out of retries sits in the dead-letter table. Without this check the client would poll
 * PROCESSING forever. Recovery (retry from the dead-letter table) is still manual: see B10.
 */
@Component
public class FailedJobDetector {

    private final ManagementService management;

    public FailedJobDetector(ManagementService management) {
        this.management = management;
    }

    public boolean hasFailedJob(String processInstanceId) {
        return processInstanceId != null
                && management.createDeadLetterJobQuery().processInstanceId(processInstanceId).count() > 0;
    }
}
