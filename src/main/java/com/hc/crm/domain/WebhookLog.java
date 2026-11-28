package com.hc.crm.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hc.crm.common.BaseEntity;
import lombok.*;

/** Webhook 投递结果审计。 */
@Data @EqualsAndHashCode(callSuper = true)
@TableName("crm_webhook_log")
public class WebhookLog extends BaseEntity {
    private Long subscriptionId;
    private String eventType;
    private String payload;
    private Integer responseStatus;
    private Integer success;
    private String errorMessage;
}
