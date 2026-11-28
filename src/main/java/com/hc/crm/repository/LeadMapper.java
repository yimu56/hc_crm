package com.hc.crm.repository;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hc.crm.domain.Lead;
import org.apache.ibatis.annotations.*;
@Mapper public interface LeadMapper extends BaseMapper<Lead> {
    /** 转化期间锁定线索，防止并发生成重复客户。 */
    @Select("SELECT * FROM crm_lead WHERE id=#{id} AND deleted=0 FOR UPDATE")
    Lead lockById(Long id);
}
