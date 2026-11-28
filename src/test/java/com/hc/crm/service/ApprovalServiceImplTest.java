package com.hc.crm.service;

import com.hc.crm.domain.*;
import com.hc.crm.repository.*;
import com.hc.crm.security.*;
import com.hc.crm.service.impl.ApprovalServiceImpl;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** 验证审批流按实际节点顺序流转，不跳过非连续编号节点。 */
@ExtendWith(MockitoExtension.class)
class ApprovalServiceImplTest {
    @InjectMocks ApprovalServiceImpl service;
    @Mock ApprovalFlowMapper flowMapper;@Mock ApprovalNodeMapper nodeMapper;@Mock ApprovalInstanceMapper instanceMapper;@Mock ApprovalTaskMapper taskMapper;
    @Mock ContractMapper contractMapper;@Mock QuoteMapper quoteMapper;@Mock OpportunityMapper opportunityMapper;@Mock WebhookService webhookService;
    @AfterEach void clear(){AuthContext.clear();}
    @Test void nonConsecutiveNodeMovesToActualNextNode(){
        AuthContext.set(new LoginUser(1L,"admin","管理员",Set.of("system:manage"),"ALL"));
        ApprovalInstance instance=new ApprovalInstance();instance.setId(1L);instance.setFlowId(2L);instance.setBizType("QUOTE");instance.setBizId(3L);instance.setStatus("PENDING");instance.setCurrentNode(1);
        ApprovalTask current=new ApprovalTask();current.setStatus("PENDING");current.setApproverId(1L);current.setNodeOrder(1);
        ApprovalTask next=new ApprovalTask();next.setStatus("WAITING");next.setNodeOrder(3);
        Quote quote=new Quote();quote.setId(3L);quote.setOpportunityId(4L);Opportunity opportunity=new Opportunity();opportunity.setId(4L);opportunity.setOwnerId(1L);
        when(instanceMapper.lockById(1L)).thenReturn(instance);when(taskMapper.lockByInstanceAndNode(1L,1)).thenReturn(current);
        when(quoteMapper.selectById(3L)).thenReturn(quote);when(opportunityMapper.selectById(4L)).thenReturn(opportunity);
        when(nodeMapper.selectList(any())).thenReturn(List.of(node(1),node(3)));when(taskMapper.selectOne(any())).thenReturn(next);
        service.approve(1L,true,"同意");
        assertEquals(3,instance.getCurrentNode());assertEquals("PENDING",instance.getStatus());assertEquals("PENDING",next.getStatus());verify(instanceMapper).updateById(instance);
    }
    private ApprovalNode node(int order){ApprovalNode value=new ApprovalNode();value.setNodeOrder(order);value.setApproverId(1L);return value;}
}
