package com.hc.crm.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hc.crm.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 厂家与商机类型的启用关系。 */
@Data @EqualsAndHashCode(callSuper = true)
@TableName("crm_manufacturer_opportunity_type")
public class ManufacturerOpportunityType extends BaseEntity {
    private Long manufacturerId;
    private Long typeId;
    private Integer enabled = 1;
}
