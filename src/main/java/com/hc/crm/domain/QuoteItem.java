package com.hc.crm.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hc.crm.common.BaseEntity;
import lombok.*;
import java.math.BigDecimal;

/** 报价单产品明细。 */
@Data @EqualsAndHashCode(callSuper = true)
@TableName("crm_quote_item")
public class QuoteItem extends BaseEntity {
    private Long quoteId;
    private Long productId;
    private String productName;
    private BigDecimal quantity;
    private BigDecimal price;
}
