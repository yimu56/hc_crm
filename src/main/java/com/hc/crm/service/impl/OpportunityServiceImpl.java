package com.hc.crm.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.hc.crm.common.BizException;
import com.hc.crm.domain.*;
import com.hc.crm.repository.*;
import com.hc.crm.security.*;
import com.hc.crm.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;

/** 商机实现，阶段概率与跟进活跃度、预计成交日期共同计算预测赢率。 */
@Service
@RequiredArgsConstructor
public class OpportunityServiceImpl implements OpportunityService {
    private final OpportunityMapper opportunityMapper; private final CustomerMapper customerMapper; private final SysConfigMapper configMapper;
    private final FollowMapper followMapper; private final StageHistoryMapper historyMapper; private final OpportunityProductMapper productMapper;
    private final CompetitorMapper competitorMapper; private final WebhookService webhookService; private final ProductMapper catalogProductMapper;
    @Override public IPage<Opportunity> page(long current, long size, String keyword, String stage, Long customerId) {
        LambdaQueryWrapper<Opportunity> query = Wrappers.<Opportunity>lambdaQuery().like(keyword != null && !keyword.isBlank(), Opportunity::getName, keyword)
                .eq(stage != null && !stage.isBlank(), Opportunity::getStageCode, stage).eq(customerId != null, Opportunity::getCustomerId, customerId).orderByDesc(Opportunity::getCreatedAt);
        DataScopes.apply(query, Opportunity::getOwnerId); return opportunityMapper.selectPage(new Page<>(current, size), query);
    }
    @Override public Opportunity get(Long id) { Opportunity value = require(id); DataScopes.verifyOwner(value.getOwnerId()); return value; }
    @Override @Transactional public Opportunity create(Opportunity value) {
        Customer customer = customerMapper.selectById(value.getCustomerId());
        if (customer == null) throw new BizException("关联客户不存在");
        DataScopes.verifyOwner(customer.getOwnerId());
        value.setId(null); value.setStatus("OPEN");
        if (AuthContext.current() != null) {
            if (value.getOwnerId() == null) value.setOwnerId(AuthContext.userId());
            else DataScopes.verifyOwner(value.getOwnerId());
        }
        SysConfig stage = stage(value.getStageCode()); int base = probability(stage); value.setWinRate(value.getWinRate() == null || value.getWinRate() == 0 ? base : value.getWinRate());
        opportunityMapper.insert(value); value.setForecastRate(calculateForecast(value, base, 0)); opportunityMapper.updateById(value);
        history(value, null, value.getStageCode(), "创建商机"); return value;
    }
    @Override public Opportunity update(Long id, Opportunity input) { Opportunity old = get(id); input.setId(id); input.setStageCode(old.getStageCode()); input.setWinRate(old.getWinRate()); input.setForecastRate(old.getForecastRate()); input.setStatus(null); input.setWonAt(null); opportunityMapper.updateById(input); return require(id); }
    @Override public void delete(Long id) { Opportunity value = get(id); if (!"OPEN".equals(value.getStatus())) throw new BizException("已赢单或输单的商机不能删除"); opportunityMapper.deleteById(id); }
    @Override @Transactional public Opportunity changeStage(Long id, String stageCode, String remark) {
        Opportunity value = get(id); SysConfig stage = stage(stageCode); String old = value.getStageCode();
        if (old.equals(stageCode)) return value;
        SysConfig oldStage = configMapper.selectOne(Wrappers.<SysConfig>lambdaQuery().eq(SysConfig::getConfigType, "SALES_STAGE")
                .eq(SysConfig::getConfigKey, old).last("LIMIT 1"));
        if (oldStage != null && oldStage.getNextCodes() != null && !oldStage.getNextCodes().isBlank()) {
            Set<String> allowed = Arrays.stream(oldStage.getNextCodes().split(",")).map(String::trim).filter(s -> !s.isEmpty()).collect(java.util.stream.Collectors.toSet());
            if (!allowed.contains(stageCode)) throw new BizException("当前阶段不允许流转到目标阶段");
        }
        int base = probability(stage); value.setStageCode(stageCode); value.setWinRate(base);
        value.setForecastRate("WON".equals(stageCode) ? 100 : "LOST".equals(stageCode) ? 0 : calculateForecast(value, base, followDays(id)));
        if ("WON".equals(stageCode)) { value.setStatus("WON"); value.setWonAt(LocalDateTime.now()); }
        else if ("LOST".equals(stageCode)) { value.setStatus("LOST"); value.setWonAt(null); }
        else { value.setStatus("OPEN"); value.setWonAt(null); }
        opportunityMapper.updateById(value); history(value, old, stageCode, remark);
        if ("WON".equals(stageCode)) webhookService.publish("opportunity.won", Map.of("opportunityId", id, "customerId", value.getCustomerId(), "amount", value.getAmount()));
        return value;
    }
    @Override public int calculateForecast(Opportunity value, int base, long recentDays) {
        if ("WON".equals(value.getStageCode())) return 100; if ("LOST".equals(value.getStageCode())) return 0;
        int score = base; if (recentDays >= 0 && recentDays <= 7) score += 10; else if (recentDays > 30) score -= 10;
        if (value.getExpectedDate() != null && value.getExpectedDate().isBefore(LocalDate.now())) score -= 15;
        if (value.getAmount() != null && value.getAmount().signum() > 0) score += 5;
        return Math.max(0, Math.min(95, score));
    }
    @Override public OpportunityProduct addProduct(OpportunityProduct item) {
        get(item.getOpportunityId());
        if (item.getProductId() == null) throw new BizException("产品不能为空");
        Product product = catalogProductMapper.selectById(item.getProductId());
        if (product == null) throw new BizException("产品不存在");
        if (!Integer.valueOf(1).equals(product.getStatus())) throw new BizException("产品已禁用，不能加入商机");
        productMapper.insert(item); return item;
    }
    @Override public List<OpportunityProduct> products(Long opportunityId) { get(opportunityId); return productMapper.selectList(Wrappers.<OpportunityProduct>lambdaQuery().eq(OpportunityProduct::getOpportunityId, opportunityId)); }
    @Override public void removeProduct(Long id) { OpportunityProduct item = productMapper.selectById(id); if (item != null) { get(item.getOpportunityId()); productMapper.deleteById(id); } }
    @Override public Competitor saveCompetitor(Competitor value) { get(value.getOpportunityId()); if (value.getId() == null) competitorMapper.insert(value); else competitorMapper.updateById(value); return value; }
    @Override public List<Competitor> competitors(Long opportunityId) { get(opportunityId); return competitorMapper.selectList(Wrappers.<Competitor>lambdaQuery().eq(Competitor::getOpportunityId, opportunityId)); }
    @Override public List<StageHistory> histories(Long opportunityId) { get(opportunityId); return historyMapper.selectList(Wrappers.<StageHistory>lambdaQuery().eq(StageHistory::getOpportunityId, opportunityId).orderByDesc(StageHistory::getCreatedAt)); }
    private long followDays(Long id) { Follow latest = followMapper.selectOne(Wrappers.<Follow>lambdaQuery().eq(Follow::getBizType,"OPPORTUNITY").eq(Follow::getBizId,id).orderByDesc(Follow::getFollowTime).last("LIMIT 1")); return latest == null ? Long.MAX_VALUE : ChronoUnit.DAYS.between(latest.getFollowTime(), LocalDateTime.now()); }
    private SysConfig stage(String code) { SysConfig value = configMapper.selectOne(Wrappers.<SysConfig>lambdaQuery().eq(SysConfig::getConfigType,"SALES_STAGE").eq(SysConfig::getConfigKey,code).eq(SysConfig::getStatus,1).last("LIMIT 1")); if (value == null) throw new BizException("销售阶段未配置或已禁用"); return value; }
    private int probability(SysConfig config) { try { return Integer.parseInt(config.getExtra()); } catch (Exception e) { return 0; } }
    private void history(Opportunity value, String from, String to, String remark) { StageHistory item = new StageHistory(); item.setOpportunityId(value.getId()); item.setFromStage(from); item.setToStage(to); item.setChangedBy(AuthContext.current() == null ? null : AuthContext.userId()); item.setRemark(remark); historyMapper.insert(item); }
    private Opportunity require(Long id) { Opportunity value = opportunityMapper.selectById(id); if (value == null) throw new BizException("商机不存在"); return value; }
}
