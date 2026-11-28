package com.hc.crm.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hc.crm.common.BaseEntity;
import jakarta.validation.constraints.*;
import lombok.*;

/** 客户发票抬头。 */
@Data @EqualsAndHashCode(callSuper = true)
@TableName("crm_invoice_title")
public class InvoiceTitle extends BaseEntity {
    @NotNull private Long customerId;
    @NotBlank private String title;
    private String taxNo;
    private String address;
    private String bankInfo;
}
