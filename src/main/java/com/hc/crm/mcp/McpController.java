package com.hc.crm.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hc.crm.config.CrmProperties;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.web.server.ResponseStatusException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

/** 独立实现 MCP Streamable HTTP 与 JSON-RPC 2.0，无外部 MCP SDK。 */
@RestController
@RequiredArgsConstructor
public class McpController {
    private final CrmProperties properties;private final McpService mcpService;private final ObjectMapper objectMapper;
    @PostMapping(value="/mcp",consumes="application/json",produces="application/json")
    public ResponseEntity<Map<String,Object>> handle(@RequestBody Map<String,Object> request,@RequestHeader(value="Authorization",required=false)String authorization,@RequestHeader(value="X-MCP-Token",required=false)String token,HttpServletResponse response){
        if(!authorized(authorization,token))return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(error(request.get("id"),-32001,"MCP 令牌无效"));
        Object id=request.get("id");String method=String.valueOf(request.get("method"));
        if(id==null)return ResponseEntity.accepted().build();
        try{
            Object result=switch(method){
                case "initialize"->{response.setHeader("Mcp-Session-Id",UUID.randomUUID().toString());yield Map.of("protocolVersion","2025-03-26","capabilities",Map.of("tools",Map.of("listChanged",false)),"serverInfo",Map.of("name","hc-crm-mcp","version","1.5.0"),"instructions","企业内部 CRM 工具，仅返回获授权的业务数据");}
                case "ping"->Map.of();
                case "tools/list"->Map.of("tools",mcpService.definitions(properties.getMcp().getEnabledTools()));
                case "tools/call"->call(request);
                default->{yield null;}
            };
            if(result==null)return ResponseEntity.ok(error(id,-32601,"方法不存在"));
            return ResponseEntity.ok(Map.of("jsonrpc","2.0","id",id,"result",result));
        }catch(Exception e){return ResponseEntity.ok(error(id,-32602,e.getMessage()==null?"工具调用失败":e.getMessage()));}
    }
    @GetMapping(value="/mcp",produces="text/event-stream")
    public SseEmitter stream(@RequestHeader(value="Authorization",required=false)String authorization,@RequestHeader(value="X-MCP-Token",required=false)String token)throws Exception{
        if(!authorized(authorization,token))throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"MCP 令牌无效");
        SseEmitter emitter=new SseEmitter(30000L);emitter.send(SseEmitter.event().name("ready").data(Map.of("server","hc-crm-mcp")));emitter.complete();return emitter;
    }
    @DeleteMapping("/mcp") public ResponseEntity<Void> deleteSession(){return ResponseEntity.ok().build();}
    private Map<String,Object> call(Map<String,Object> request)throws Exception{
        @SuppressWarnings("unchecked")Map<String,Object> params=(Map<String,Object>)request.getOrDefault("params",Map.of());String name=String.valueOf(params.get("name"));
        if(!properties.getMcp().getEnabledTools().contains(name))throw new IllegalArgumentException("工具未开放或不存在");
        @SuppressWarnings("unchecked")Map<String,Object> args=(Map<String,Object>)params.getOrDefault("arguments",Map.of());Object data=mcpService.call(name,args);
        String json=objectMapper.writeValueAsString(data);Map<String,Object> result=new LinkedHashMap<>();result.put("content",List.of(Map.of("type","text","text",json)));result.put("structuredContent",data);result.put("isError",false);return result;
    }
    private boolean authorized(String authorization,String token){String supplied=authorization!=null&&authorization.startsWith("Bearer ")?authorization.substring(7):token;if(supplied==null)return false;return MessageDigest.isEqual(supplied.getBytes(StandardCharsets.UTF_8),properties.getMcp().getToken().getBytes(StandardCharsets.UTF_8));}
    private Map<String,Object> error(Object id,int code,String message){return Map.of("jsonrpc","2.0","id",Objects.requireNonNullElse(id,""),"error",Map.of("code",code,"message",message));}
}
