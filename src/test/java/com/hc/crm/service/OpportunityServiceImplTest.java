package com.hc.crm.service;

import com.hc.crm.domain.Opportunity;
import com.hc.crm.repository.*;
import com.hc.crm.service.impl.OpportunityServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import java.math.BigDecimal;
import java.time.LocalDate;
import static org.junit.jupiter.api.Assertions.*;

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
}
