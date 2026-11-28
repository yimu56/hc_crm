package com.hc.crm.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.hc.crm.common.BizException;
import com.hc.crm.domain.*;
import com.hc.crm.repository.*;
import com.hc.crm.security.*;
import com.hc.crm.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/** 审批流实现，业务记录、实例和当前任务均使用事务行锁。 */
@Service
@RequiredArgsConstructor
public class ApprovalServiceImpl implements ApprovalService {
    private final ApprovalFlowMapper flowMapper; private final ApprovalNodeMapper nodeMapper; private final ApprovalInstanceMapper instanceMapper;
    private final ApprovalTaskMapper taskMapper; private final ContractMapper contractMapper; private final QuoteMapper quoteMapper;
    private final OpportunityMapper opportunityMapper; private final WebhookService webhookService;
    @Override @Transactional public ApprovalInstance submit(String bizType, Long bizId) {
        String type=bizType.toUpperCase(Locale.ROOT);lockBusiness(type,bizId);
        if(instanceMapper.selectCount(Wrappers.<ApprovalInstance>lambdaQuery().eq(ApprovalInstance::getBizType,type).eq(ApprovalInstance::getBizId,bizId).eq(ApprovalInstance::getStatus,"PENDING"))>0)throw new BizException("该记录已有进行中的审批");
        ApprovalFlow flow=flowMapper.selectOne(Wrappers.<ApprovalFlow>lambdaQuery().eq(ApprovalFlow::getBizType,type).eq(ApprovalFlow::getEnabled,1).orderByDesc(ApprovalFlow::getId).last("LIMIT 1"));
        if(flow==null)throw new BizException("未配置可用审批流程");List<ApprovalNode> nodes=nodes(flow.getId());if(nodes.isEmpty())throw new BizException("审批流程没有节点");
        setBusinessStatus(type,bizId,"APPROVING",false);
        int first=nodes.get(0).getNodeOrder();ApprovalInstance instance=new ApprovalInstance();instance.setBizType(type);instance.setBizId(bizId);instance.setFlowId(flow.getId());instance.setCurrentNode(first);instance.setSubmitterId(AuthContext.userId());instanceMapper.insert(instance);
        for(ApprovalNode node:nodes){ApprovalTask task=new ApprovalTask();task.setInstanceId(instance.getId());task.setNodeOrder(node.getNodeOrder());task.setApproverId(node.getApproverId());task.setStatus(node.getNodeOrder().equals(first)?"PENDING":"WAITING");taskMapper.insert(task);}
        return instance;
    }
    @Override @Transactional public ApprovalInstance approve(Long instanceId,boolean approved,String comment) {
        ApprovalInstance instance=instanceMapper.lockById(instanceId);if(instance==null)throw new BizException("审批实例不存在");if(!"PENDING".equals(instance.getStatus()))throw new BizException("审批已结束");authorizeInstance(instance);
        ApprovalTask task=taskMapper.lockByInstanceAndNode(instanceId,instance.getCurrentNode());
        if(task==null||!"PENDING".equals(task.getStatus()))throw new BizException("当前审批任务不可处理");
        if(!AuthContext.get().isAdmin()&&!AuthContext.userId().equals(task.getApproverId()))throw new BizException(403,"仅指定审批人可处理");
        task.setStatus(approved?"APPROVED":"REJECTED");task.setComment(comment);task.setApprovedAt(LocalDateTime.now());taskMapper.updateById(task);
        if(!approved){instance.setStatus("REJECTED");instanceMapper.updateById(instance);setBusinessStatus(instance.getBizType(),instance.getBizId(),"DRAFT",false);return instance;}
        ApprovalNode nextNode=nodes(instance.getFlowId()).stream().filter(x->x.getNodeOrder()>instance.getCurrentNode()).findFirst().orElse(null);
        if(nextNode!=null){
            ApprovalTask next=taskMapper.selectOne(Wrappers.<ApprovalTask>lambdaQuery().eq(ApprovalTask::getInstanceId,instanceId).eq(ApprovalTask::getNodeOrder,nextNode.getNodeOrder()).last("LIMIT 1"));
            if(next==null)throw new BizException("下一审批节点任务缺失");next.setStatus("PENDING");taskMapper.updateById(next);instance.setCurrentNode(nextNode.getNodeOrder());
        }else{
            instance.setStatus("APPROVED");Contract contract=setBusinessStatus(instance.getBizType(),instance.getBizId(),"APPROVED",true);
            if(contract!=null){if(contract.getEffectiveDate()==null){contract.setEffectiveDate(LocalDate.now());contractMapper.updateById(contract);}webhookService.publish("contract.effective",Map.of("contractId",contract.getId(),"contractNo",contract.getContractNo(),"amount",contract.getAmount()));}
        }
        instanceMapper.updateById(instance);return instance;
    }
    @Override public Map<String,Object> detail(Long instanceId) { ApprovalInstance instance=require(instanceId);authorizeInstance(instance);return Map.of("instance",instance,"tasks",taskMapper.selectList(Wrappers.<ApprovalTask>lambdaQuery().eq(ApprovalTask::getInstanceId,instanceId).orderByAsc(ApprovalTask::getNodeOrder))); }
    @Override public List<ApprovalInstance> myTasks() {
        List<Long> ids=taskMapper.selectList(Wrappers.<ApprovalTask>lambdaQuery().eq(ApprovalTask::getApproverId,AuthContext.userId()).eq(ApprovalTask::getStatus,"PENDING")).stream().map(ApprovalTask::getInstanceId).toList();
        if(ids.isEmpty())return List.of();return instanceMapper.selectBatchIds(ids).stream().filter(x->{authorizeInstance(x);return true;}).toList();
    }
    @Override public ApprovalFlow saveFlow(ApprovalFlow flow) { flow.setBizType(flow.getBizType().toUpperCase(Locale.ROOT));if(flow.getId()==null)flowMapper.insert(flow);else flowMapper.updateById(flow);return flow; }
    @Override public ApprovalNode saveNode(ApprovalNode node) {
        if(node.getNodeOrder()==null||node.getNodeOrder()<1||node.getApproverId()==null)throw new BizException("节点序号和审批人不能为空");
        if(nodeMapper.selectCount(Wrappers.<ApprovalNode>lambdaQuery().eq(ApprovalNode::getFlowId,node.getFlowId()).eq(ApprovalNode::getNodeOrder,node.getNodeOrder()).ne(node.getId()!=null,ApprovalNode::getId,node.getId()))>0)throw new BizException("同一流程的节点序号不能重复");
        if(node.getId()==null)nodeMapper.insert(node);else nodeMapper.updateById(node);return node;
    }
    @Override public List<ApprovalFlow> flows() { return flowMapper.selectList(Wrappers.<ApprovalFlow>lambdaQuery().orderByDesc(ApprovalFlow::getId)); }
    @Override public List<ApprovalNode> nodes(Long flowId) { return nodeMapper.selectList(Wrappers.<ApprovalNode>lambdaQuery().eq(ApprovalNode::getFlowId,flowId).orderByAsc(ApprovalNode::getNodeOrder)); }
    private void lockBusiness(String type,Long id){
        if("CONTRACT".equals(type)){Contract contract=contractMapper.lockById(id);if(contract==null)throw new BizException("合同不存在");DataScopes.verifyOwner(contract.getOwnerId());if(!"DRAFT".equals(contract.getStatus()))throw new BizException("仅草稿合同可提交审批");return;}
        if("QUOTE".equals(type)||"DISCOUNT".equals(type)){Quote quote=quoteMapper.lockById(id);if(quote==null)throw new BizException("报价单不存在");authorizeQuote(quote);if(!"DRAFT".equals(quote.getStatus()))throw new BizException("仅草稿报价单可提交审批");return;}
        throw new BizException("不支持的审批业务类型");
    }
    private Contract setBusinessStatus(String type,Long id,String status,boolean finalApproval){
        if("CONTRACT".equals(type)){Contract contract=contractMapper.selectById(id);if(contract==null)throw new BizException("合同不存在");contract.setStatus(finalApproval?"EFFECTIVE":status);contractMapper.updateById(contract);return contract;}
        Quote quote=quoteMapper.selectById(id);if(quote==null)throw new BizException("报价单不存在");quote.setStatus(status);quoteMapper.updateById(quote);return null;
    }
    private void authorizeInstance(ApprovalInstance instance){if("CONTRACT".equals(instance.getBizType())){Contract contract=contractMapper.selectById(instance.getBizId());if(contract==null)throw new BizException("合同不存在");DataScopes.verifyOwner(contract.getOwnerId());}else{Quote quote=quoteMapper.selectById(instance.getBizId());if(quote==null)throw new BizException("报价单不存在");authorizeQuote(quote);}}
    private void authorizeQuote(Quote quote){Opportunity opportunity=opportunityMapper.selectById(quote.getOpportunityId());if(opportunity==null)throw new BizException("关联商机不存在");DataScopes.verifyOwner(opportunity.getOwnerId());}
    private ApprovalInstance require(Long id){ApprovalInstance value=instanceMapper.selectById(id);if(value==null)throw new BizException("审批实例不存在");return value;}
}
