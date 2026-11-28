package com.hc.crm.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.hc.crm.common.ApiResponse;
import com.hc.crm.domain.*;
import com.hc.crm.security.RequirePermission;
import com.hc.crm.service.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.util.*;

/** 线索 REST API。 */
@RestController
@RequestMapping("/api/leads")
@RequiredArgsConstructor
public class LeadController {
    private final LeadService leadService; private final FollowService followService;
    public record AssignRequest(@NotEmpty List<Long> ids,@NotNull Long ownerId){}
    public record ConvertRequest(Long ownerId){}
    public record FollowRequest(@NotBlank String followType,@NotNull java.time.LocalDateTime followTime,@NotBlank String content,String nextPlan){}
    @GetMapping @RequirePermission("lead:view") public ApiResponse<IPage<Lead>> page(@RequestParam(defaultValue="1")long current,@RequestParam(defaultValue="20")long size,@RequestParam(required=false)String keyword,@RequestParam(required=false)String status,@RequestParam(required=false)Long ownerId){return ApiResponse.ok(leadService.page(current,size,keyword,status,ownerId));}
    @PostMapping @RequirePermission("lead:edit") public ApiResponse<Lead> create(@Valid @RequestBody Lead lead){return ApiResponse.ok(leadService.create(lead));}
    @GetMapping("/{id}") @RequirePermission("lead:view") public ApiResponse<Lead> get(@PathVariable Long id){return ApiResponse.ok(leadService.get(id));}
    @PutMapping("/{id}") @RequirePermission("lead:edit") public ApiResponse<Lead> update(@PathVariable Long id,@Valid @RequestBody Lead lead){return ApiResponse.ok(leadService.update(id,lead));}
    @DeleteMapping("/{id}") @RequirePermission("lead:edit") public ApiResponse<Void> delete(@PathVariable Long id){leadService.delete(id);return ApiResponse.ok();}
    @GetMapping("/duplicates") @RequirePermission("lead:view") public ApiResponse<Map<String,Object>> duplicates(@RequestParam(required=false)String companyName,@RequestParam(required=false)String phone,@RequestParam(required=false)Long excludeId){return ApiResponse.ok(leadService.duplicates(companyName,phone,excludeId));}
    @PutMapping("/assign") @RequirePermission("lead:edit") public ApiResponse<Void> assign(@Valid @RequestBody AssignRequest request){leadService.assign(request.ids(),request.ownerId());return ApiResponse.ok();}
    @PostMapping("/{id}/follows") @RequirePermission("lead:edit") public ApiResponse<Follow> follow(@PathVariable Long id,@Valid @RequestBody FollowRequest request){Follow follow=new Follow();follow.setFollowType(request.followType());follow.setFollowTime(request.followTime());follow.setContent(request.content());follow.setNextPlan(request.nextPlan());return ApiResponse.ok(leadService.follow(id,follow));}
    @GetMapping("/{id}/follows") @RequirePermission("lead:view") public ApiResponse<List<Follow>> follows(@PathVariable Long id){leadService.get(id);return ApiResponse.ok(followService.list("LEAD",id));}
    @PostMapping("/{id}/convert") @RequirePermission("lead:convert") public ApiResponse<LeadService.ConversionResult> convert(@PathVariable Long id,@RequestBody(required=false)ConvertRequest request){return ApiResponse.ok(leadService.convert(id,request==null?null:request.ownerId()));}
    @PostMapping("/import") @RequirePermission("lead:edit") public ApiResponse<Map<String,Object>> importFile(@RequestParam("file")MultipartFile file){return ApiResponse.ok(leadService.importFile(file));}
    @GetMapping("/export") @RequirePermission("lead:view") public ResponseEntity<byte[]> export(@RequestParam(defaultValue="xlsx")String format){boolean csv="csv".equalsIgnoreCase(format);String filename=csv?"leads.csv":"leads.xlsx";return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename="+filename).contentType(csv?MediaType.TEXT_PLAIN:MediaType.APPLICATION_OCTET_STREAM).body(leadService.exportFile(format));}
    @GetMapping("/mappings") @RequirePermission("lead:view") public ApiResponse<List<LeadFieldMapping>> mappings(){return ApiResponse.ok(leadService.mappings());}
}
