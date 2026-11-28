package com.hc.crm.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hc.crm.common.BaseEntity;
import lombok.*;
import java.math.BigDecimal;

/** 根据模板生成的报价单。 */
@Data @EqualsAndHashCode(callSuper = true)
@TableName("crm_quote")
public class Quote extends BaseEntity {
    private String quoteNo;
    private Long opportunityId;
    private Long customerId;
    private BigDecimal amount;
    private String status = "DRAFT";
    private String contentHtml;
}
