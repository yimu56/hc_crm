package com.hc.crm.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hc.crm.common.BaseEntity;
import lombok.*;
import java.math.BigDecimal;

/** 商机关联产品及成交价格。 */
@Data @EqualsAndHashCode(callSuper = true)
@TableName("crm_opportunity_product")
public class OpportunityProduct extends BaseEntity {
    private Long opportunityId;
    private Long productId;
    private BigDecimal quantity;
    private BigDecimal price;
}
