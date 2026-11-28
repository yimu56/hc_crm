package com.hc.crm.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hc.crm.config.CrmProperties;
import com.hc.crm.domain.*;
import com.hc.crm.repository.*;
import com.hc.crm.service.WebhookService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.CompletableFuture;

/** 事务提交后投递事件，使用 HMAC-SHA256 签名并记录结果。 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WebhookServiceImpl implements WebhookService {
    private final WebhookSubscriptionMapper subscriptionMapper;
    private final WebhookLogMapper logMapper;
    private final ObjectMapper objectMapper;
    private final CrmProperties properties;

    @Override
    public void publish(String eventType, Map<String, Object> data) {
        Runnable task = () -> CompletableFuture.runAsync(() -> deliver(eventType, data));
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() { @Override public void afterCommit() { task.run(); } });
        } else task.run();
    }
    private void deliver(String eventType, Map<String, Object> data) {
        try {
            Map<String, Object> event = new LinkedHashMap<>();
            event.put("id", UUID.randomUUID().toString()); event.put("event", eventType); event.put("timestamp", System.currentTimeMillis()); event.put("data", data);
            String payload = objectMapper.writeValueAsString(event);
            for (WebhookSubscription sub : subscriptionMapper.selectList(null)) {
                if (!Integer.valueOf(1).equals(sub.getEnabled()) || (!sub.getEvents().equals("*") && !Arrays.asList(sub.getEvents().split(",")).contains(eventType))) continue;
                send(sub, eventType, payload);
            }
        } catch (Exception e) { log.warn("Webhook 事件处理失败：{}", e.getMessage()); }
    }
    private void send(WebhookSubscription sub, String eventType, String payload) {
        WebhookLog audit = new WebhookLog(); audit.setSubscriptionId(sub.getId()); audit.setEventType(eventType); audit.setPayload(payload);
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(sub.getUrl())).timeout(Duration.ofMillis(properties.getWebhookTimeoutMs()))
                    .header("Content-Type", "application/json").header("X-CRM-Event", eventType).POST(HttpRequest.BodyPublishers.ofString(payload));
            if (sub.getSecret() != null && !sub.getSecret().isBlank()) builder.header("X-CRM-Signature", "sha256=" + hmac(payload, sub.getSecret()));
            HttpResponse<String> response = HttpClient.newBuilder().connectTimeout(Duration.ofMillis(properties.getWebhookTimeoutMs())).build()
                    .send(builder.build(), HttpResponse.BodyHandlers.ofString());
            audit.setResponseStatus(response.statusCode()); audit.setSuccess(response.statusCode() >= 200 && response.statusCode() < 300 ? 1 : 0);
            if (audit.getSuccess() == 0) audit.setErrorMessage("HTTP " + response.statusCode());
        } catch (Exception e) {
            audit.setSuccess(0); audit.setErrorMessage(e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
            if (audit.getErrorMessage().length() > 950) audit.setErrorMessage(audit.getErrorMessage().substring(0, 950));
        }
        logMapper.insert(audit);
    }
    private String hmac(String payload, String secret) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256"); mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
    }
}
