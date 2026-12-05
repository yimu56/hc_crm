package com.hc.crm.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hc.crm.common.BaseEntity;
import lombok.*;

/** 销售阶段、字段选项和模板等元数据。 */
@Data @EqualsAndHashCode(callSuper = true)
@TableName("sys_config")
public class SysConfig extends BaseEntity {
    private String configType;
    private String configKey;
    private String configValue;
    private String extra;
    private Integer sortOrder;
    private Integer status = 1;
    private Integer durationDays = 0;
    private String nextCodes;
}
