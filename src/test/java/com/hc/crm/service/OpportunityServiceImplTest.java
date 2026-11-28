package com.hc.crm.service;

import com.hc.crm.common.BizException;
import com.hc.crm.domain.*;
import com.hc.crm.repository.*;
import com.hc.crm.security.*;
import com.hc.crm.service.impl.OpportunityServiceImpl;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** 验证阶段基础概率、活跃度和逾期因素对预测赢率的影响。 */
@ExtendWith(MockitoExtension.class)
class OpportunityServiceImplTest {
    @InjectMocks OpportunityServiceImpl service;
    @Mock OpportunityMapper opportunityMapper;@Mock CustomerMapper customerMapper;@Mock SysConfigMapper configMapper;
    @Mock FollowMapper followMapper;@Mock StageHistoryMapper historyMapper;@Mock OpportunityProductMapper productMapper;
    @Mock CompetitorMapper competitorMapper;@Mock WebhookService webhookService;
    @Test void activeOpportunityGetsForecastBonus(){Opportunity value=new Opportunity();value.setStageCode("PROPOSAL");value.setAmount(BigDecimal.TEN);assertEquals(65,service.calculateForecast(value,50,3));}
    @Test void overdueOpportunityGetsPenalty(){Opportunity value=new Opportunity();value.setStageCode("PROPOSAL");value.setAmount(BigDecimal.ZERO);value.setExpectedDate(LocalDate.now().minusDays(1));assertEquals(25,service.calculateForecast(value,50,40));}
    @Test void terminalStagesHaveFixedForecast(){Opportunity value=new Opportunity();value.setStageCode("WON");assertEquals(100,service.calculateForecast(value,10,100));value.setStageCode("LOST");assertEquals(0,service.calculateForecast(value,90,0));}
    @AfterEach void clearContext(){AuthContext.clear();}

    @Test void updatePreservesSystemRates(){
        Opportunity old=new Opportunity();old.setId(1L);old.setStageCode("WON");old.setWinRate(100);old.setForecastRate(100);
        when(opportunityMapper.selectById(1L)).thenReturn(old);
        Opportunity input=new Opportunity();input.setAmount(new BigDecimal("300000"));
        service.update(1L,input);ArgumentCaptor<Opportunity> captor=ArgumentCaptor.forClass(Opportunity.class);
        verify(opportunityMapper).updateById(captor.capture());
        assertEquals(100,captor.getValue().getWinRate());assertEquals(100,captor.getValue().getForecastRate());assertEquals("WON",captor.getValue().getStageCode());
    }

    @Test void createRejectsForeignCustomer(){
        AuthContext.set(new LoginUser(2L,"sales_a","销售A",Set.of(),"SELF"));
        Customer customer=new Customer();customer.setId(10L);customer.setOwnerId(1L);when(customerMapper.selectById(10L)).thenReturn(customer);
        Opportunity input=new Opportunity();input.setCustomerId(10L);input.setOwnerId(2L);
        BizException error=assertThrows(BizException.class,()->service.create(input));
        assertEquals(403,error.getCode());verifyNoInteractions(opportunityMapper,configMapper);
    }

    @Test void createRejectsForeignOwner(){
        AuthContext.set(new LoginUser(2L,"sales_a","销售A",Set.of(),"SELF"));
        Customer customer=new Customer();customer.setId(10L);customer.setOwnerId(2L);when(customerMapper.selectById(10L)).thenReturn(customer);
        Opportunity input=new Opportunity();input.setCustomerId(10L);input.setOwnerId(1L);
        BizException error=assertThrows(BizException.class,()->service.create(input));
        assertEquals(403,error.getCode());verifyNoInteractions(opportunityMapper,configMapper);
    }
}
