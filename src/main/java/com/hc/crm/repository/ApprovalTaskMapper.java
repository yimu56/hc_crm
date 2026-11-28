package com.hc.crm.repository;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hc.crm.domain.ApprovalTask;
import org.apache.ibatis.annotations.*;
@Mapper public interface ApprovalTaskMapper extends BaseMapper<ApprovalTask> {
    @Select("SELECT * FROM crm_approval_task WHERE instance_id=#{instanceId} AND node_order=#{nodeOrder} AND deleted=0 FOR UPDATE")
    ApprovalTask lockByInstanceAndNode(@Param("instanceId") Long instanceId, @Param("nodeOrder") Integer nodeOrder);
}
