package com.hc.crm.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hc.crm.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 产品分类。 */
@Data @EqualsAndHashCode(callSuper = true)
@TableName("crm_product_category")
public class ProductCategory extends BaseEntity {
    private String name;
    private Integer status = 1;
    private Integer sortOrder = 0;
    private String remark;
}
