package com.hc.crm.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.hc.crm.common.BizException;
import com.hc.crm.domain.*;
import com.hc.crm.repository.*;
import com.hc.crm.security.*;
import com.hc.crm.service.FollowService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.util.*;

/** 跟进记录统一落库，写入和查询前校验父记录归属。 */
@Service
@RequiredArgsConstructor
public class FollowServiceImpl implements FollowService {
    private final FollowMapper followMapper;
    private final LeadMapper leadMapper;
    private final CustomerMapper customerMapper;
    private final OpportunityMapper opportunityMapper;
    @Override public Follow create(Follow follow) {
        follow.setId(null); follow.setBizType(follow.getBizType().toUpperCase(Locale.ROOT));
        authorizeParent(follow.getBizType(), follow.getBizId());
        if (AuthContext.current() != null) follow.setCreatorId(AuthContext.userId());
        followMapper.insert(follow); return follow;
    }
    @Override public List<Follow> list(String bizType, Long bizId) {
        String type = bizType.toUpperCase(Locale.ROOT); authorizeParent(type, bizId);
        return followMapper.selectList(Wrappers.<Follow>lambdaQuery().eq(Follow::getBizType, type).eq(Follow::getBizId, bizId).orderByDesc(Follow::getFollowTime));
    }
    private void authorizeParent(String type, Long id) {
        switch (type) {
            case "LEAD" -> { Lead value = leadMapper.selectById(id); if (value == null) throw new BizException("线索不存在"); DataScopes.verifyOwner(value.getOwnerId()); }
            case "CUSTOMER" -> { Customer value = customerMapper.selectById(id); if (value == null) throw new BizException("客户不存在"); DataScopes.verifyOwner(value.getOwnerId()); }
            case "OPPORTUNITY" -> { Opportunity value = opportunityMapper.selectById(id); if (value == null) throw new BizException("商机不存在"); DataScopes.verifyOwner(value.getOwnerId()); }
            default -> throw new BizException("不支持的跟进业务类型");
        }
    }
}
