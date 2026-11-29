package com.hc.crm.service;
import java.util.Map;
/** AI Skills：自然语言录入、智能查重、跟进摘要和客户汇总。 */
public interface AiService {
    Map<String,Object> createLeadFromText(String text,String authorization);
    Map<String,Object> smartDuplicate(String companyName,String phone,String authorization);
    Map<String,Object> followSummary(String bizType,Long bizId,String authorization);
    Map<String,Object> customerSummary(Long customerId,String authorization);
    Map<String,Object> createFollowFromText(String text,String authorization);
}
