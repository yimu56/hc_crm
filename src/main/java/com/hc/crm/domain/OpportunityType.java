package com.hc.crm.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hc.crm.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 商机类型。 */
@Data @EqualsAndHashCode(callSuper = true)
@TableName("crm_opportunity_type")
public class OpportunityType extends BaseEntity {
    private String code;
    private String name;
    private Integer status = 1;
    private Integer sortOrder = 0;
    private String remark;
}
