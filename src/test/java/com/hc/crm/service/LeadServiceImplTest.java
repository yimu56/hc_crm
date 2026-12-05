package com.hc.crm.service;

import com.hc.crm.common.BizException;
import com.hc.crm.domain.*;
import com.hc.crm.repository.*;
import com.hc.crm.security.*;
import com.hc.crm.service.impl.LeadServiceImpl;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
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
        SysConfig initialStage=new SysConfig();initialStage.setConfigKey("DISCOVERY");initialStage.setExtra("10");initialStage.setStatus(1);initialStage.setSortOrder(1);
        when(configMapper.selectOne(any())).thenReturn(initialStage);
        doAnswer(x->{((Customer)x.getArgument(0)).setId(10L);return 1;}).when(customerMapper).insert(any(Customer.class));
        doAnswer(x->{((Contact)x.getArgument(0)).setId(20L);return 1;}).when(contactMapper).insert(any(Contact.class));
        doAnswer(x->{((Opportunity)x.getArgument(0)).setId(30L);return 1;}).when(opportunityMapper).insert(any(Opportunity.class));
        LeadService.ConversionResult result=service.convert(1L,null);
        assertEquals(10L,result.customer().getId());assertEquals(10L,result.contact().getCustomerId());assertEquals(10L,result.opportunity().getCustomerId());
        assertEquals("CONVERTED",lead.getFollowStatus());assertEquals(10L,lead.getConvertedCustomerId());verify(webhookService).publish(eq("lead.converted"),any());
    }
    @Test void convertedLeadCannotBeConvertedAgain(){lead.setFollowStatus("CONVERTED");when(leadMapper.lockById(1L)).thenReturn(lead);assertThrows(BizException.class,()->service.convert(1L,null));verify(customerMapper,never()).insert(any(Customer.class));}
    @AfterEach void clearContext(){AuthContext.clear();}

    @Test void createRejectsForeignOwner(){
        AuthContext.set(new LoginUser(2L,"sales_a","销售A",Set.of(),"SELF"));
        Lead input=new Lead();input.setCompanyName("越权线索");input.setOwnerId(1L);
        BizException error=assertThrows(BizException.class,()->service.create(input));
        assertEquals(403,error.getCode());verifyNoInteractions(leadMapper);
    }

    @Test void duplicateKeyIsReturnedAsBusinessError(){
        when(leadMapper.selectList(any())).thenReturn(List.of());when(customerMapper.selectList(any())).thenReturn(List.of());when(contactMapper.selectList(any())).thenReturn(List.of());
        doThrow(new DuplicateKeyException("uk_lead_active_company")).when(leadMapper).insert(any(Lead.class));
        Lead input=new Lead();input.setCompanyName("重复线索");input.setPhone("13800000000");
        BizException error=assertThrows(BizException.class,()->service.create(input));
        assertEquals("已存在相同公司名或电话的线索",error.getMessage());
    }

    @Test void concurrentCreateKeepsOnlyOneLead() throws Exception {
        when(leadMapper.selectList(any())).thenReturn(List.of());when(customerMapper.selectList(any())).thenReturn(List.of());when(contactMapper.selectList(any())).thenReturn(List.of());
        AtomicInteger inserted=new AtomicInteger();
        doAnswer(invocation->{if(inserted.incrementAndGet()>1)throw new DuplicateKeyException("uk_lead_active_company");return 1;}).when(leadMapper).insert(any(Lead.class));
        ExecutorService pool=Executors.newFixedThreadPool(10);CountDownLatch start=new CountDownLatch(1);List<Future<Boolean>> results=new ArrayList<>();
        try{
            for(int i=0;i<10;i++)results.add(pool.submit(()->{start.await();Lead input=new Lead();input.setCompanyName("并发重复线索");input.setPhone("13800000000");try{service.create(input);return true;}catch(BizException e){return false;}}));
            start.countDown();int succeeded=0,rejected=0;
            for(Future<Boolean> result:results){if(result.get(5,TimeUnit.SECONDS))succeeded++;else rejected++;}
            assertEquals(1,succeeded);assertEquals(9,rejected);verify(leadMapper,times(10)).insert(any(Lead.class));
        }finally{pool.shutdownNow();}
    }

    @Test void deleteCascadesLeadFollows(){
        when(leadMapper.selectById(1L)).thenReturn(lead);service.delete(1L);
        verify(followMapper).delete(any());verify(leadMapper).deleteById(1L);
    }
}
