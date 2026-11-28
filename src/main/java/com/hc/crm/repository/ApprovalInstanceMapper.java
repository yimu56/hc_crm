package com.hc.crm.repository;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hc.crm.domain.ApprovalInstance;
import org.apache.ibatis.annotations.*;
@Mapper public interface ApprovalInstanceMapper extends BaseMapper<ApprovalInstance> {
    @Select("SELECT * FROM crm_approval_instance WHERE id=#{id} AND deleted=0 FOR UPDATE")
    ApprovalInstance lockById(Long id);
}
