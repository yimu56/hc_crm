package com.hc.crm.service;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.hc.crm.domain.*;
import java.util.List;
/** 商机、产品、竞争对手与阶段服务。 */
public interface OpportunityService {
    IPage<Opportunity> page(long current, long size, String keyword, String stage, Long customerId);
    Opportunity create(Opportunity opportunity); Opportunity update(Long id, Opportunity opportunity); Opportunity get(Long id); void delete(Long id);
    Opportunity changeStage(Long id, String stageCode, String remark);
    int calculateForecast(Opportunity opportunity, int baseProbability, long recentFollowDays);
    OpportunityProduct addProduct(OpportunityProduct item); List<OpportunityProduct> products(Long opportunityId); void removeProduct(Long id);
    Competitor saveCompetitor(Competitor competitor); List<Competitor> competitors(Long opportunityId);
    List<StageHistory> histories(Long opportunityId);
}
