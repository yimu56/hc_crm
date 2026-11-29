package com.hc.crm.service.impl;

import com.hc.crm.common.*;
import com.hc.crm.domain.Follow;
import com.hc.crm.domain.Lead;
import com.hc.crm.service.AiService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.*;

/** Skills 通过本机 REST API 执行，完整复用 JWT、RBAC 和数据权限。 */
@Service
public class AiServiceImpl implements AiService {
    private final RestClient restClient;
    public AiServiceImpl(RestClient.Builder builder,@Value("${server.port:8080}")int port){this.restClient=builder.baseUrl("http://127.0.0.1:"+port).build();}
    @Override public Map<String,Object> createLeadFromText(String text,String authorization) {
        if(text==null||text.isBlank())throw new BizException("自然语言内容不能为空");
        Lead lead=new Lead();lead.setCompanyName(match(text,"([\\p{IsHan}A-Za-z0-9（）()_-]{2,80}?公司)"));
        if(lead.getCompanyName()==null)lead.setCompanyName(match(text,"(?:公司|客户)名称[:：\\s]+([^，,。；;\\s]+)"));
        lead.setContactName(match(text,"联系人[:：\\s]*([\\p{IsHan}·]{2,20})"));lead.setPhone(match(text,"(?<!\\d)(1\\d{10}|\\d[\\d+()-]{6,18}\\d)(?!\\d)"));
        lead.setEmail(match(text,"([A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,})"));lead.setProductInterest(match(text,"意向产品[:：\\s]*([^，,。；;]+)"));
        if(lead.getCompanyName()==null)throw new BizException("无法识别公司名称，请使用“为某某公司创建线索，联系人张三，电话……”格式");
        if(text.contains("官网"))lead.setSourceChannel("WEBSITE");else if(text.contains("转介绍"))lead.setSourceChannel("REFERRAL");else if(text.contains("电话"))lead.setSourceChannel("PHONE");
        if(text.contains("高意向"))lead.setIntentionLevel("HIGH");else if(text.contains("低意向"))lead.setIntentionLevel("LOW");else lead.setIntentionLevel("MEDIUM");
        ApiResponse<Map<String,Object>> response=restClient.post().uri("/api/leads").header("Authorization",authorization).body(lead).retrieve().body(new ParameterizedTypeReference<>(){});
        return Map.of("parsed",lead,"result",Objects.requireNonNull(response).data());
    }
    @Override public Map<String,Object> smartDuplicate(String companyName,String phone,String authorization) {
        ApiResponse<Map<String,Object>> response=restClient.get().uri(uri->uri.path("/api/leads/duplicates").queryParam("companyName",companyName).queryParam("phone",phone).build()).header("Authorization",authorization).retrieve().body(new ParameterizedTypeReference<>(){});
        Map<String,Object> data=Objects.requireNonNull(response).data();return Map.of("suggestion",Boolean.TRUE.equals(data.get("duplicate"))?"存在相似记录，建议合并或继续核实":"未发现重复记录，可以新建","detail",data);
    }
    @Override public Map<String,Object> followSummary(String bizType,Long bizId,String authorization) {
        ApiResponse<List<Map<String,Object>>> response=restClient.get().uri("/api/follows?bizType={type}&bizId={id}",bizType,bizId).header("Authorization",authorization).retrieve().body(new ParameterizedTypeReference<>(){});
        List<Map<String,Object>> list=Objects.requireNonNull(response).data();Map<String,Long> types=new LinkedHashMap<>();
        for(Map<String,Object> item:list)types.merge(String.valueOf(item.get("followType")),1L,Long::sum);
        String latest=list.isEmpty()?"暂无跟进记录":String.valueOf(list.get(0).get("content"));String next=list.stream().map(x->String.valueOf(x.get("nextPlan"))).filter(x->x!=null&&!x.equals("null")&&!x.isBlank()).findFirst().orElse("暂无下一步计划");
        return Map.of("count",list.size(),"byType",types,"summary","共 "+list.size()+" 次跟进。最近跟进："+latest+"。下一步："+next);
    }
    @Override public Map<String,Object> customerSummary(Long customerId,String authorization) {
        ApiResponse<Map<String,Object>> response=restClient.get().uri("/api/customers/{id}/360",customerId).header("Authorization",authorization).retrieve().body(new ParameterizedTypeReference<>(){});
        Map<String,Object> data=Objects.requireNonNull(response).data();Map<?,?> customer=(Map<?,?>)data.get("customer");
        String text="客户 "+customer.get("companyName")+"：商机 "+((List<?>)data.get("opportunities")).size()+" 个，合同 "+((List<?>)data.get("contracts")).size()+" 份，商机金额 "+data.get("opportunityAmount")+"，累计回款 "+data.get("receivedAmount")+"。";
        return Map.of("summary",text,"detail",data);
    }
    @Override public Map<String,Object> createFollowFromText(String text,String authorization) {
        if(text==null||text.isBlank())throw new BizException("自然语言内容不能为空");
        String company=match(text,"([\\p{IsHan}A-Za-z0-9（）()_-]{2,80}?公司)");
        if(company==null)throw new BizException("无法识别公司名称，请使用“在某某公司创建一条跟进：拜访，讨论方案”格式");
        String followType="电话";
        if(text.contains("拜访"))followType="拜访";else if(text.contains("邮件"))followType="邮件";
        else if(text.contains("微信"))followType="微信";else if(text.contains("会议"))followType="会议";
        String content=text.replace(company,"").replaceAll("(创建一条跟进|跟进记录|跟进|拜访|电话|邮件|微信|会议|记录|：|:)", " ").replaceAll("\\s+"," ").trim();
        if(content.isBlank())content="跟进记录";
        String nextPlan=match(text,"(?:下一步|后续|计划)[:：\\s]*([^，,。；;]+)");
        ApiResponse<Map<String,Object>> resp=restClient.get().uri(uri->uri.path("/api/customers").queryParam("keyword",company).queryParam("size",10).build()).header("Authorization",authorization).retrieve().body(new ParameterizedTypeReference<>(){});
        Map<String,Object> data=Objects.requireNonNull(resp).data();
        List<?> records=(List<?>)data.getOrDefault("records",List.of());
        if(records.isEmpty())throw new BizException("未找到客户「"+company+"」，请先确认客户已创建");
        Map<?,?> customer=(Map<?,?>)records.get(0);
        Follow follow=new Follow();
        follow.setBizType("CUSTOMER");follow.setBizId(Long.valueOf(String.valueOf(customer.get("id"))));
        follow.setFollowType(followType);follow.setFollowTime(LocalDateTime.now());
        follow.setContent(content);follow.setNextPlan(nextPlan);
        ApiResponse<Map<String,Object>> created=restClient.post().uri("/api/follows").header("Authorization",authorization).body(follow).retrieve().body(new ParameterizedTypeReference<>(){});
        return Map.of("customer",company,"followType",followType,"result",Objects.requireNonNull(created).data());
    }
    private String match(String text,String regex){Matcher matcher=Pattern.compile(regex).matcher(text);return matcher.find()?matcher.group(1).trim():null;}
}
