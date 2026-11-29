package com.hc.crm.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hc.crm.common.BaseEntity;
import jakarta.validation.constraints.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** 销售商机，赢率和预测赢率分别保存人工判断与系统计算值。 */
@Data @EqualsAndHashCode(callSuper = true)
@TableName("crm_opportunity")
public class Opportunity extends BaseEntity {
    @NotBlank(message = "商机名称不能为空") @Size(max = 200, message = "商机名称不能超过200字") private String name;
    @NotNull(message = "关联客户不能为空") private Long customerId;
    @NotNull(message = "金额不能为空") @DecimalMin(value = "0", message = "金额不能小于零") private BigDecimal amount;
    @NotBlank(message = "销售阶段不能为空") private String stageCode;
    @Min(0) @Max(100) private Integer winRate = 0;
    private Integer forecastRate = 0;
    private LocalDate expectedDate;
    private Long ownerId;
    private String status = "OPEN";
    private LocalDateTime wonAt;
}
