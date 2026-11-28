package com.hc.crm.service;
import com.hc.crm.domain.*;
import java.util.*;
/** 可配置串行审批流服务。 */
public interface ApprovalService {
    ApprovalInstance submit(String bizType, Long bizId);
    ApprovalInstance approve(Long instanceId, boolean approved, String comment);
    Map<String, Object> detail(Long instanceId);
    List<ApprovalInstance> myTasks();
    ApprovalFlow saveFlow(ApprovalFlow flow); ApprovalNode saveNode(ApprovalNode node);
    List<ApprovalFlow> flows(); List<ApprovalNode> nodes(Long flowId);
}
