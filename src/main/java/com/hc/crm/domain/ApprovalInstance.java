package com.hc.crm.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hc.crm.common.BaseEntity;
import lombok.*;

/** 一次业务审批的运行实例。 */
@Data @EqualsAndHashCode(callSuper = true)
@TableName("crm_approval_instance")
public class ApprovalInstance extends BaseEntity {
    private String bizType;
    private Long bizId;
    private Long flowId;
    private String status = "PENDING";
    private Integer currentNode = 1;
    private Long submitterId;
}
