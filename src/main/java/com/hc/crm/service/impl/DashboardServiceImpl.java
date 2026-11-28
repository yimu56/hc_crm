package com.hc.crm.service.impl;

import com.hc.crm.common.BizException;
import com.hc.crm.repository.DashboardMapper;
import com.hc.crm.security.*;
import com.hc.crm.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.time.*;
import java.time.temporal.TemporalAdjusters;
import java.util.*;

/** 将日、周、月、年参数转换为左闭右开时间范围。 */
@Service
@RequiredArgsConstructor
public class DashboardServiceImpl implements DashboardService {
    private final DashboardMapper dashboardMapper;
    @Override public Map<String,Object> overview(String period,String date) {
        LocalDate day; try { day=date==null||date.isBlank()?LocalDate.now():LocalDate.parse(date); } catch(DateTimeException e){throw new BizException("日期格式应为 yyyy-MM-dd");}
        String unit=period==null?"MONTH":period.toUpperCase(Locale.ROOT); LocalDate first; LocalDate end;
        switch(unit){case "DAY"->first=day;case "WEEK"->first=day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));case "MONTH"->first=day.withDayOfMonth(1);case "YEAR"->first=day.withDayOfYear(1);default->throw new BizException("统计周期仅支持 DAY/WEEK/MONTH/YEAR");}
        end=switch(unit){case "DAY"->first.plusDays(1);case "WEEK"->first.plusWeeks(1);case "MONTH"->first.plusMonths(1);case "YEAR"->first.plusYears(1);default->throw new IllegalStateException();};
        LoginUser user=AuthContext.current();Long ownerId=user!=null&&"SELF".equals(user.dataScope())?user.id():null;
        Map<String,Object> result=new LinkedHashMap<>();result.put("period",unit);result.put("start",first);result.put("endExclusive",end);result.put("metrics",dashboardMapper.summary(first.atStartOfDay(),end.atStartOfDay(),ownerId));result.put("funnel",dashboardMapper.funnel(ownerId));return result;
    }
}
