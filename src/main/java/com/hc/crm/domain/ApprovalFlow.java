package com.hc.crm.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hc.crm.common.BaseEntity;
import jakarta.validation.constraints.NotBlank;
import lombok.*;

/** 可配置审批流程。 */
@Data @EqualsAndHashCode(callSuper = true)
@TableName("crm_approval_flow")
public class ApprovalFlow extends BaseEntity {
    @NotBlank private String bizType;
    @NotBlank private String name;
    private Integer enabled = 1;
}
