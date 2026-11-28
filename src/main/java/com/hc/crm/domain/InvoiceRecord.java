package com.hc.crm.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hc.crm.common.BaseEntity;
import jakarta.validation.constraints.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 开票申请及完成记录。 */
@Data @EqualsAndHashCode(callSuper = true)
@TableName("crm_invoice_record")
public class InvoiceRecord extends BaseEntity {
    @NotNull private Long contractId;
    @NotNull private Long titleId;
    private String invoiceNo;
    @NotNull @DecimalMin("0.01") private BigDecimal amount;
    private String status = "APPLIED";
    private LocalDateTime issuedAt;
}
