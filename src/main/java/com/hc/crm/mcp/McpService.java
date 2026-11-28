package com.hc.crm.mcp;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.hc.crm.common.BizException;
import com.hc.crm.domain.*;
import com.hc.crm.repository.*;
import com.hc.crm.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/** MCP 工具参数校验与业务服务编排。 */
@Service
@RequiredArgsConstructor
public class McpService {
    private final LeadService leadService;private final CustomerMapper customerMapper;private final OpportunityService opportunityService;
    private final FollowService followService;private final DashboardService dashboardService;
    public List<Map<String,Object>> definitions(Set<String> enabled){
        List<Map<String,Object>> all=new ArrayList<>();
        all.add(tool("create_lead","创建销售线索",Map.of("type","object","required",List.of("companyName"),"properties",Map.of("companyName",string("公司名称"),"contactName",string("联系人"),"phone",string("电话"),"email",string("邮箱"),"sourceChannel",string("来源渠道"),"productInterest",string("意向产品"),"intentionLevel",string("意向等级"),"ownerId",number("负责人用户 ID")))));
        all.add(tool("query_customers","按公司名称查询客户",Map.of("type","object","properties",Map.of("keyword",string("公司名称关键词"),"limit",number("最多返回条数，默认 20")))));
        all.add(tool("update_opportunity_stage","更新商机销售阶段",Map.of("type","object","required",List.of("opportunityId","stageCode"),"properties",Map.of("opportunityId",number("商机 ID"),"stageCode",string("阶段编码"),"remark",string("变更备注")))));
        all.add(tool("create_follow","录入跟进记录",Map.of("type","object","required",List.of("bizType","bizId","followType","content"),"properties",Map.of("bizType",string("LEAD/CUSTOMER/OPPORTUNITY"),"bizId",number("业务记录 ID"),"followType",string("电话/拜访/邮件"),"content",string("跟进内容"),"nextPlan",string("下一步计划"),"followTime",string("ISO 时间，可选")))));
        all.add(tool("sales_statistics","查询销售统计和漏斗",Map.of("type","object","properties",Map.of("period",string("DAY/WEEK/MONTH/YEAR"),"date",string("统计日期 yyyy-MM-dd")))));
        return all.stream().filter(x->enabled.contains(x.get("name"))).toList();
    }
    public Object call(String name,Map<String,Object> args){
        return switch(name){
            case "create_lead"->{Lead value=new Lead();value.setCompanyName(required(args,"companyName"));value.setContactName(text(args,"contactName"));value.setPhone(text(args,"phone"));value.setEmail(text(args,"email"));value.setSourceChannel(text(args,"sourceChannel"));value.setProductInterest(text(args,"productInterest"));value.setIntentionLevel(text(args,"intentionLevel"));value.setOwnerId(longValue(args,"ownerId"));yield leadService.create(value);}
            case "query_customers"->{int limit=Math.max(1,Math.min(50,(int)longValue(args,"limit",20)));String keyword=text(args,"keyword");yield customerMapper.selectList(Wrappers.<Customer>lambdaQuery().like(keyword!=null&&!keyword.isBlank(),Customer::getCompanyName,keyword).orderByDesc(Customer::getId).last("LIMIT "+limit));}
            case "update_opportunity_stage"->opportunityService.changeStage(longRequired(args,"opportunityId"),required(args,"stageCode"),text(args,"remark"));
            case "create_follow"->{Follow value=new Follow();value.setBizType(required(args,"bizType"));value.setBizId(longRequired(args,"bizId"));value.setFollowType(required(args,"followType"));value.setContent(required(args,"content"));value.setNextPlan(text(args,"nextPlan"));String time=text(args,"followTime");value.setFollowTime(time==null?LocalDateTime.now():LocalDateTime.parse(time));yield followService.create(value);}
            case "sales_statistics"->dashboardService.overview(text(args,"period"),text(args,"date"));
            default->throw new BizException("未知 MCP 工具");
        };
    }
    private Map<String,Object> tool(String name,String description,Map<String,Object> schema){return Map.of("name",name,"description",description,"inputSchema",schema);}
    private Map<String,Object> string(String description){return Map.of("type","string","description",description);}
    private Map<String,Object> number(String description){return Map.of("type","number","description",description);}
    private String required(Map<String,Object> args,String key){String value=text(args,key);if(value==null||value.isBlank())throw new BizException("缺少参数 "+key);return value;}
    private String text(Map<String,Object> args,String key){Object value=args.get(key);return value==null?null:String.valueOf(value);}
    private Long longRequired(Map<String,Object> args,String key){Long value=longValue(args,key);if(value==null)throw new BizException("缺少参数 "+key);return value;}
    private Long longValue(Map<String,Object> args,String key){return longValue(args,key,0)==0&&!args.containsKey(key)?null:longValue(args,key,0);}
    private long longValue(Map<String,Object> args,String key,long fallback){Object value=args.get(key);if(value==null)return fallback;if(value instanceof Number n)return n.longValue();return Long.parseLong(String.valueOf(value));}
}
