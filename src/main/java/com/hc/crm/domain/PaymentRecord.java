package com.hc.crm.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hc.crm.common.BaseEntity;
import jakarta.validation.constraints.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 实际到账记录。 */
@Data @EqualsAndHashCode(callSuper = true)
@TableName("crm_payment_record")
public class PaymentRecord extends BaseEntity {
    @NotNull private Long planId;
    private Long contractId;
    @NotNull @DecimalMin("0.01") private BigDecimal amount;
    @NotNull private LocalDateTime paidAt;
    private String transactionNo;
    private String remark;
}
