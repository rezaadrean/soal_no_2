package com.example.checkout;

import org.camunda.bpm.engine.ExternalTaskService;
import org.camunda.bpm.engine.ManagementService;
import org.camunda.bpm.engine.RuntimeService;
import org.camunda.bpm.engine.externaltask.LockedExternalTask;
import org.camunda.bpm.engine.runtime.ProcessInstance;
import org.camunda.bpm.engine.test.Deployment;
import org.camunda.bpm.engine.test.ProcessEngineRule;
import org.junit.Rule;
import org.junit.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.camunda.bpm.engine.test.assertions.bpmn.BpmnAwareTests.*;
import static org.assertj.core.api.Assertions.assertThat;

public class CheckoutProcessTest {

  @Rule
  public ProcessEngineRule engineRule = new ProcessEngineRule();

  private void completeNext(ExternalTaskService svc, String topic) {
    List<LockedExternalTask> tasks = svc.fetchAndLock(1, "testWorker")
        .topic(topic, 1000L).execute();
    assertThat(tasks).withFailMessage("Expected external task for topic " + topic).isNotEmpty();
    svc.complete(tasks.get(0).getId(), "testWorker", new HashMap<>());
  }

  @Test
  @Deployment(resources = "bpmn/checkout-process.bpmn")
  public void happyPath_success() {
    RuntimeService runtime = engineRule.getRuntimeService();
    ExternalTaskService external = engineRule.getExternalTaskService();

    ProcessInstance pi = runtime.startProcessInstanceByKey("checkout_process");

    completeNext(external, "cart.validate");
    completeNext(external, "pricing.compute");
    completeNext(external, "inventory.reserve");
    completeNext(external, "payment.intent.create");

    Map<String, Object> vars = new HashMap<>();
    vars.put("paymentStatus", "SUCCESS");
    runtime.createMessageCorrelation("payment.status")
        .processInstanceId(pi.getId())
        .setVariables(vars)
        .correlate();

    completeNext(external, "order.create");
    completeNext(external, "shipping.arrange");
    completeNext(external, "notify.success");

    assertThat(processInstanceQuery().processInstanceId(pi.getId()).singleResult()).isNull();
  }

  @Test
  @Deployment(resources = "bpmn/checkout-process.bpmn")
  public void failedPayment_path() {
    RuntimeService runtime = engineRule.getRuntimeService();
    ExternalTaskService external = engineRule.getExternalTaskService();

    ProcessInstance pi = runtime.startProcessInstanceByKey("checkout_process");

    completeNext(external, "cart.validate");
    completeNext(external, "pricing.compute");
    completeNext(external, "inventory.reserve");
    completeNext(external, "payment.intent.create");

    Map<String, Object> vars = new HashMap<>();
    vars.put("paymentStatus", "FAILED");
    runtime.createMessageCorrelation("payment.status")
        .processInstanceId(pi.getId())
        .setVariables(vars)
        .correlate();

    completeNext(external, "inventory.release");
    completeNext(external, "notify.failure");

    assertThat(processInstanceQuery().processInstanceId(pi.getId()).singleResult()).isNull();
  }

  @Test
  @Deployment(resources = "bpmn/checkout-process.bpmn")
  public void timeout_flow() {
    RuntimeService runtime = engineRule.getRuntimeService();
    ExternalTaskService external = engineRule.getExternalTaskService();
    ManagementService mgmt = engineRule.getManagementService();

    ProcessInstance pi = runtime.startProcessInstanceByKey("checkout_process");

    completeNext(external, "cart.validate");
    completeNext(external, "pricing.compute");
    completeNext(external, "inventory.reserve");
    completeNext(external, "payment.intent.create");

    // execute timer job to simulate 15 minutes timeout
    String jobId = mgmt.createJobQuery().timers().singleResult().getId();
    mgmt.executeJob(jobId);

    completeNext(external, "inventory.release");
    completeNext(external, "notify.failure");

    assertThat(processInstanceQuery().processInstanceId(pi.getId()).singleResult()).isNull();
  }
}
