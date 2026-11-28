package com.hc.crm.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hc.crm.common.BaseEntity;
import jakarta.validation.constraints.*;
import lombok.*;
import java.math.BigDecimal;

/** 产品目录。 */
@Data @EqualsAndHashCode(callSuper = true)
@TableName("crm_product")
public class Product extends BaseEntity {
    @NotBlank(message = "产品名称不能为空") private String name;
    private String specification;
    @NotNull(message = "产品价格不能为空") @DecimalMin("0") private BigDecimal price;
    private String category;
    private Integer status = 1;
}
