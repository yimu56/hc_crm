package com.hc.crm.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hc.crm.common.BaseEntity;
import lombok.*;

/** 审批节点，按 node_order 串行处理。 */
@Data @EqualsAndHashCode(callSuper = true)
@TableName("crm_approval_node")
public class ApprovalNode extends BaseEntity {
    private Long flowId;
    private Integer nodeOrder;
    private String nodeName;
    private Long approverId;
}
