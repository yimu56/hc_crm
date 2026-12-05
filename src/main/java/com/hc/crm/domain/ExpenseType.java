package com.hc.crm.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hc.crm.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 收入、支出费用类型。 */
@Data @EqualsAndHashCode(callSuper = true)
@TableName("crm_expense_type")
public class ExpenseType extends BaseEntity {
    private String code;
    private String name;
    private String direction;
    private Integer status = 1;
    private Integer sortOrder = 0;
    private String remark;
}
