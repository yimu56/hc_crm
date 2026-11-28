package com.hc.crm.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hc.crm.common.BaseEntity;
import jakarta.validation.constraints.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDate;

/** 销售合同及附件路径。 */
@Data @EqualsAndHashCode(callSuper = true)
@TableName("crm_contract")
public class Contract extends BaseEntity {
    private String contractNo;
    private Long opportunityId;
    @NotNull(message = "客户不能为空") private Long customerId;
    @NotNull(message = "合同金额不能为空") @DecimalMin(value = "0.01", message = "合同金额必须大于零") private BigDecimal amount;
    private LocalDate signDate;
    private LocalDate effectiveDate;
    private LocalDate expiryDate;
    private String status = "DRAFT";
    private String attachmentUrl;
    private Long ownerId;
}
