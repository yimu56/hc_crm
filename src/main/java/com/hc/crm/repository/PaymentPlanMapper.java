package com.hc.crm.repository;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hc.crm.domain.PaymentPlan;
import org.apache.ibatis.annotations.*;
@Mapper public interface PaymentPlanMapper extends BaseMapper<PaymentPlan> {
    /** 到账登记时锁定计划行，防止并发超额回款。 */
    @Select("SELECT * FROM crm_payment_plan WHERE id=#{id} AND deleted=0 FOR UPDATE")
    PaymentPlan lockById(Long id);
}
