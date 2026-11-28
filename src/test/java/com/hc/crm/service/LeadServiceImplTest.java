package com.hc.crm.service;

import com.hc.crm.common.BizException;
import com.hc.crm.domain.*;
import com.hc.crm.repository.*;
import com.hc.crm.service.impl.LeadServiceImpl;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** 验证线索转化同时生成三类业务记录且不能重复转化。 */
@ExtendWith(MockitoExtension.class)
class LeadServiceImplTest {
    @InjectMocks LeadServiceImpl service;
    @Mock LeadMapper leadMapper;@Mock CustomerMapper customerMapper;@Mock ContactMapper contactMapper;@Mock OpportunityMapper opportunityMapper;
    @Mock FollowMapper followMapper;@Mock LeadFieldMappingMapper mappingMapper;@Mock SysConfigMapper configMapper;@Mock WebhookService webhookService;
    private Lead lead;
    @BeforeEach void init(){lead=new Lead();lead.setId(1L);lead.setCompanyName("测试科技有限公司");lead.setContactName("张三");lead.setPhone("13800000000");lead.setProductInterest("咨询服务");lead.setOwnerId(1L);lead.setFollowStatus("NEW");}
    @Test void convertCreatesCustomerContactAndOpportunity(){
        when(leadMapper.lockById(1L)).thenReturn(lead);when(customerMapper.selectList(any())).thenReturn(List.of());when(mappingMapper.selectList(any())).thenReturn(List.of());
        doAnswer(x->{((Customer)x.getArgument(0)).setId(10L);return 1;}).when(customerMapper).insert(any(Customer.class));
        doAnswer(x->{((Contact)x.getArgument(0)).setId(20L);return 1;}).when(contactMapper).insert(any(Contact.class));
        doAnswer(x->{((Opportunity)x.getArgument(0)).setId(30L);return 1;}).when(opportunityMapper).insert(any(Opportunity.class));
        LeadService.ConversionResult result=service.convert(1L,null);
        assertEquals(10L,result.customer().getId());assertEquals(10L,result.contact().getCustomerId());assertEquals(10L,result.opportunity().getCustomerId());
        assertEquals("CONVERTED",lead.getFollowStatus());assertEquals(10L,lead.getConvertedCustomerId());verify(webhookService).publish(eq("lead.converted"),any());
    }
    @Test void convertedLeadCannotBeConvertedAgain(){lead.setFollowStatus("CONVERTED");when(leadMapper.lockById(1L)).thenReturn(lead);assertThrows(BizException.class,()->service.convert(1L,null));verify(customerMapper,never()).insert(any(Customer.class));}
}
