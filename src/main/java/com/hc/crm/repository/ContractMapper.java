package com.hc.crm.repository;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hc.crm.domain.Contract;
import org.apache.ibatis.annotations.*;
@Mapper public interface ContractMapper extends BaseMapper<Contract> {
    /** 串行化同一合同的回款计划和审批提交。 */
    @Select("SELECT * FROM crm_contract WHERE id=#{id} AND deleted=0 FOR UPDATE")
    Contract lockById(Long id);
}
