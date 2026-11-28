package com.hc.crm.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hc.crm.common.BaseEntity;
import lombok.*;

/** 商机阶段变更审计记录。 */
@Data @EqualsAndHashCode(callSuper = true)
@TableName("crm_opportunity_stage_history")
public class StageHistory extends BaseEntity {
    private Long opportunityId;
    private String fromStage;
    private String toStage;
    private Long changedBy;
    private String remark;
}
