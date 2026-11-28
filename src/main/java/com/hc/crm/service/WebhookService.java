package com.hc.crm.service;
import java.util.Map;
/** 业务事件异步通知。 */
public interface WebhookService { void publish(String eventType, Map<String, Object> data); }
