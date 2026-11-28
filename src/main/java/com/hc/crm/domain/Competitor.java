package com.hc.crm.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hc.crm.common.BaseEntity;
import jakarta.validation.constraints.NotBlank;
import lombok.*;

/** 商机竞争对手记录。 */
@Data @EqualsAndHashCode(callSuper = true)
@TableName("crm_opportunity_competitor")
public class Competitor extends BaseEntity {
    private Long opportunityId;
    @NotBlank(message = "竞争对手名称不能为空") private String name;
    private String strength;
    private String weakness;
    private String remark;
}
