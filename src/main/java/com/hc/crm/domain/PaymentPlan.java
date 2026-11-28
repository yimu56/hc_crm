package com.hc.crm.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hc.crm.common.BaseEntity;
import jakarta.validation.constraints.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDate;

/** 合同回款计划。 */
@Data @EqualsAndHashCode(callSuper = true)
@TableName("crm_payment_plan")
public class PaymentPlan extends BaseEntity {
    @NotNull private Long contractId;
    @NotNull private Integer periodNo;
    @NotNull @DecimalMin("0.01") private BigDecimal amount;
    private BigDecimal receivedAmount = BigDecimal.ZERO;
    @NotNull private LocalDate dueDate;
    private String status = "PENDING";
}
