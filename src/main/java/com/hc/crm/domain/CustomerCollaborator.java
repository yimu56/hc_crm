package com.hc.crm.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hc.crm.common.BaseEntity;
import lombok.*;

/** 客户协作人关系。 */
@Data @EqualsAndHashCode(callSuper = true)
@TableName("crm_customer_collaborator")
public class CustomerCollaborator extends BaseEntity { private Long customerId; private Long userId; }
