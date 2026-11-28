package com.hc.crm.service;
import com.hc.crm.domain.Follow;
import java.util.List;
/** 通用跟进记录服务。 */
public interface FollowService { Follow create(Follow follow); List<Follow> list(String bizType, Long bizId); }
