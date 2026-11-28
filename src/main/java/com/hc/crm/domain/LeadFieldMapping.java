package com.hc.crm.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hc.crm.common.BaseEntity;
import lombok.*;

/** 线索转化字段映射配置。 */
@Data @EqualsAndHashCode(callSuper = true)
@TableName("crm_lead_field_mapping")
public class LeadFieldMapping extends BaseEntity {
    private String sourceField;
    private String targetField;
    private Integer enabled = 1;
}
