package com.hc.crm.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hc.crm.common.BaseEntity;
import lombok.*;
import java.time.LocalDateTime;

/** 可追溯的节点审批任务。 */
@Data @EqualsAndHashCode(callSuper = true)
@TableName("crm_approval_task")
public class ApprovalTask extends BaseEntity {
    private Long instanceId;
    private Integer nodeOrder;
    private Long approverId;
    private String status = "WAITING";
    private String comment;
    private LocalDateTime approvedAt;
}
