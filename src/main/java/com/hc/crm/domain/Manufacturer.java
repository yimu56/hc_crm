package com.hc.crm.domain;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.hc.crm.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.util.List;

/** 厂家及其可经营的商机类型。 */
@Data @EqualsAndHashCode(callSuper = true)
@TableName("crm_manufacturer")
public class Manufacturer extends BaseEntity {
    private String code;
    private String name;
    private String contactName;
    private String contactPhone;
    private Integer status = 1;
    private String remark;
    @TableField(exist = false)
    private List<Long> typeIds;
}
