package com.hc.crm.controller;
import com.hc.crm.common.ApiResponse;
import com.hc.crm.security.RequirePermission;
import com.hc.crm.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
/** 数据概览 REST API。 */
@RestController @RequestMapping("/api/dashboard") @RequiredArgsConstructor
public class DashboardController {
    private final DashboardService dashboardService;
    @GetMapping @RequirePermission("dashboard:view") public ApiResponse<Map<String,Object>> overview(@RequestParam(defaultValue="MONTH")String period,@RequestParam(required=false)String date){return ApiResponse.ok(dashboardService.overview(period,date));}
}
