package com.hc.crm.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hc.crm.common.BaseEntity;
import lombok.*;

/** 业务事件 Webhook 订阅。 */
@Data @EqualsAndHashCode(callSuper = true)
@TableName("crm_webhook_subscription")
public class WebhookSubscription extends BaseEntity {
    private String name;
    private String url;
    private String events;
    private String secret;
    private Integer enabled = 1;
}
