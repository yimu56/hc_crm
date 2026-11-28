package com.hc.crm.controller;

import com.hc.crm.common.*;
import com.hc.crm.domain.Follow;
import com.hc.crm.security.AuthContext;
import com.hc.crm.service.FollowService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.*;

/** 通用跟进 API，按业务类型动态检查菜单权限。 */
@RestController @RequestMapping("/api/follows") @RequiredArgsConstructor
public class FollowController {
    private final FollowService followService;
    @PostMapping public ApiResponse<Follow> create(@Valid @RequestBody Follow value){authorize(value.getBizType(),":edit");return ApiResponse.ok(followService.create(value));}
    @GetMapping public ApiResponse<List<Follow>> list(@RequestParam String bizType,@RequestParam Long bizId){authorize(bizType,":view");return ApiResponse.ok(followService.list(bizType,bizId));}
    private void authorize(String bizType,String action){
        String domain=switch(bizType.toUpperCase(Locale.ROOT)){case "LEAD"->"lead";case "CUSTOMER"->"customer";case "OPPORTUNITY"->"opportunity";default->throw new BizException("不支持的跟进业务类型");};
        if(!AuthContext.get().permissions().contains(domain+action))throw new BizException(403,"缺少操作权限");
    }
}
