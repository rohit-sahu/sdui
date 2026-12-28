package com.sdui.platform.journey;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import org.flowable.engine.RepositoryService;
import org.flowable.engine.RuntimeService;
import org.flowable.engine.repository.Deployment;
import org.flowable.engine.runtime.ProcessInstance;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

/**
 * B5/B7: an async service task that fails ends up in the dead-letter table, and the detector sees it.
 * Uses a throw-away process deployed by the test and removed afterwards.
 * Can take up to a minute: it waits for the async executor to run out of retries.
 */
@SpringBootTest
@TestPropertySource(properties = {"sdui.uploads.dir=target/test-uploads", "sdui.config.cache-enabled=false"})
class FailedJobDetectorTest {

    private static final String BPMN = """
            <?xml version="1.0" encoding="UTF-8"?>
            <definitions xmlns="http://www.omg.org/spec/BPMN/20100524/MODEL"
                         xmlns:flowable="http://flowable.org/bpmn" targetNamespace="http://sdui.example/test">
              <process id="failingAsyncTest" isExecutable="true">
                <startEvent id="s"/>
                <sequenceFlow id="f1" sourceRef="s" targetRef="boom"/>
                <serviceTask id="boom" flowable:async="true" flowable:delegateExpression="${noSuchDelegateBean}">
                  <extensionElements>
                    <flowable:failedJobRetryTimeCycle>R1/PT1S</flowable:failedJobRetryTimeCycle>
                  </extensionElements>
                </serviceTask>
                <sequenceFlow id="f2" sourceRef="boom" targetRef="e"/>
                <endEvent id="e"/>
              </process>
            </definitions>
            """;

    @Autowired RepositoryService repository;
    @Autowired RuntimeService runtime;
    @Autowired FailedJobDetector detector;

    @Test
    void unknownOrMissingProcessHasNoFailedJob() {
        assertFalse(detector.hasFailedJob(null));
        assertFalse(detector.hasFailedJob("no-such-process-instance"));
    }

    @Test
    void anAsyncTaskThatKeepsFailingIsDetected() {
        Deployment d = repository.createDeployment().name("failing-async-test")
                .addString("failing-async-test.bpmn20.xml", BPMN).deploy();
        try {
            ProcessInstance pi = runtime.startProcessInstanceByKey("failingAsyncTest");
            await().atMost(Duration.ofSeconds(90)).pollInterval(Duration.ofMillis(500))
                    .until(() -> detector.hasFailedJob(pi.getId()));
            assertTrue(detector.hasFailedJob(pi.getId()));
        } finally {
            repository.deleteDeployment(d.getId(), true);
        }
    }
}
