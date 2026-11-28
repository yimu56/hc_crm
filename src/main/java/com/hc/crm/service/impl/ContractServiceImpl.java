package com.hc.crm.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.hc.crm.common.BizException;
import com.hc.crm.config.CrmProperties;
import com.hc.crm.domain.*;
import com.hc.crm.repository.*;
import com.hc.crm.security.*;
import com.hc.crm.service.ContractService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.nio.file.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/** 合同及报价单实现，附件仅允许常见文档扩展名。 */
@Service
@RequiredArgsConstructor
public class ContractServiceImpl implements ContractService {
    private final ContractMapper contractMapper; private final CustomerMapper customerMapper; private final OpportunityMapper opportunityMapper;
    private final OpportunityProductMapper opportunityProductMapper; private final ProductMapper productMapper; private final QuoteMapper quoteMapper;
    private final QuoteItemMapper quoteItemMapper; private final CrmProperties properties;
    @Override public IPage<Contract> page(long current, long size, String keyword, String status, Long customerId) {
        LambdaQueryWrapper<Contract> query = Wrappers.<Contract>lambdaQuery().like(keyword != null && !keyword.isBlank(), Contract::getContractNo, keyword)
                .eq(status != null && !status.isBlank(), Contract::getStatus, status).eq(customerId != null, Contract::getCustomerId, customerId).orderByDesc(Contract::getCreatedAt);
        DataScopes.apply(query, Contract::getOwnerId); return contractMapper.selectPage(new Page<>(current, size), query);
    }
    @Override public Contract get(Long id) { Contract value = require(id); DataScopes.verifyOwner(value.getOwnerId()); return value; }
    @Override public Contract create(Contract value) {
        Customer customer = customerMapper.selectById(value.getCustomerId());
        if (customer == null) throw new BizException("关联客户不存在");
        DataScopes.verifyOwner(customer.getOwnerId());
        value.setId(null); value.setStatus("DRAFT");
        if (value.getOwnerId() == null && AuthContext.current() != null) value.setOwnerId(AuthContext.userId());
        DataScopes.verifyOwner(value.getOwnerId());
        if (value.getContractNo() == null || value.getContractNo().isBlank()) value.setContractNo(number("HT")); contractMapper.insert(value); return value;
    }
    @Override public Contract update(Long id, Contract input) { Contract old = get(id); if (!"DRAFT".equals(old.getStatus())) throw new BizException("仅草稿合同可编辑"); input.setId(id); input.setStatus(null); contractMapper.updateById(input); return require(id); }
    @Override public void delete(Long id) { Contract old = get(id); if (!"DRAFT".equals(old.getStatus())) throw new BizException("仅草稿合同可删除"); contractMapper.deleteById(id); }
    @Override public String saveAttachment(Long id, String originalFilename, byte[] bytes) {
        get(id); String name = Objects.requireNonNullElse(originalFilename, "attachment"); String extension = name.contains(".") ? name.substring(name.lastIndexOf('.')).toLowerCase(Locale.ROOT) : "";
        if (!Set.of(".pdf",".doc",".docx",".xls",".xlsx",".png",".jpg",".jpeg").contains(extension)) throw new BizException("附件格式不受支持");
        try {
            Path directory = Paths.get(properties.getUploadDir(), "contracts", String.valueOf(id)); Files.createDirectories(directory);
            Path target = directory.resolve(UUID.randomUUID() + extension).normalize(); if (!target.startsWith(directory)) throw new BizException("附件路径不合法"); Files.write(target, bytes);
            Contract value = require(id); String path = target.toAbsolutePath().toString(); value.setAttachmentUrl(value.getAttachmentUrl() == null || value.getAttachmentUrl().isBlank() ? path : value.getAttachmentUrl() + ";" + path); contractMapper.updateById(value); return path;
        } catch (java.io.IOException e) { throw new BizException("附件保存失败"); }
    }
    @Override @Transactional public Quote generateQuote(Long opportunityId) {
        Opportunity opportunity = opportunityMapper.selectById(opportunityId); if (opportunity == null) throw new BizException("商机不存在");
        DataScopes.verifyOwner(opportunity.getOwnerId());
        Customer customer = customerMapper.selectById(opportunity.getCustomerId()); List<OpportunityProduct> source = opportunityProductMapper.selectList(Wrappers.<OpportunityProduct>lambdaQuery().eq(OpportunityProduct::getOpportunityId, opportunityId));
        Quote quote = new Quote(); quote.setQuoteNo(number("BJ")); quote.setOpportunityId(opportunityId); quote.setCustomerId(customer.getId()); quote.setAmount(opportunity.getAmount()); quoteMapper.insert(quote);
        List<QuoteItem> items = new ArrayList<>();
        for (OpportunityProduct item : source) { Product product = productMapper.selectById(item.getProductId()); if (product == null) continue; QuoteItem detail = new QuoteItem(); detail.setQuoteId(quote.getId()); detail.setProductId(product.getId()); detail.setProductName(product.getName()); detail.setQuantity(item.getQuantity()); detail.setPrice(item.getPrice()); quoteItemMapper.insert(detail); items.add(detail); }
        if (items.isEmpty()) { QuoteItem detail = new QuoteItem(); detail.setQuoteId(quote.getId()); detail.setProductName(opportunity.getName()); detail.setQuantity(BigDecimal.ONE); detail.setPrice(opportunity.getAmount()); quoteItemMapper.insert(detail); items.add(detail); }
        BigDecimal total = items.stream().map(x -> x.getPrice().multiply(x.getQuantity())).reduce(BigDecimal.ZERO, BigDecimal::add); quote.setAmount(total);
        StringBuilder html = new StringBuilder("<!doctype html><html lang=\"zh-CN\"><meta charset=\"utf-8\"><title>报价单 ").append(escape(quote.getQuoteNo())).append("</title><body style=\"font-family:Arial,'Microsoft YaHei',sans-serif;max-width:900px;margin:40px auto;color:#243247\"><h1>企业内部报价单</h1><p>报价编号：").append(escape(quote.getQuoteNo())).append("</p><p>客户名称：").append(escape(customer.getCompanyName())).append("</p><table border=\"1\" cellspacing=\"0\" cellpadding=\"10\" style=\"border-collapse:collapse;width:100%\"><thead><tr><th>产品/服务</th><th>数量</th><th>单价</th><th>小计</th></tr></thead><tbody>");
        for (QuoteItem item : items) html.append("<tr><td>").append(escape(item.getProductName())).append("</td><td>").append(item.getQuantity()).append("</td><td>").append(item.getPrice()).append("</td><td>").append(item.getPrice().multiply(item.getQuantity())).append("</td></tr>");
        html.append("</tbody></table><h2 style=\"text-align:right\">合计：¥").append(total).append("</h2><p>生成日期：").append(LocalDate.now()).append("</p></body></html>");
        quote.setContentHtml(html.toString()); quoteMapper.updateById(quote); return quote;
    }
    @Override public List<Quote> quotes(Long opportunityId) { Opportunity opportunity=opportunityMapper.selectById(opportunityId);if(opportunity==null)throw new BizException("商机不存在");DataScopes.verifyOwner(opportunity.getOwnerId());return quoteMapper.selectList(Wrappers.<Quote>lambdaQuery().eq(Quote::getOpportunityId, opportunityId).orderByDesc(Quote::getCreatedAt)); }
    @Override public List<QuoteItem> quoteItems(Long quoteId) { Quote quote=quoteMapper.selectById(quoteId);if(quote==null)throw new BizException("报价单不存在");Opportunity opportunity=opportunityMapper.selectById(quote.getOpportunityId());if(opportunity==null)throw new BizException("关联商机不存在");DataScopes.verifyOwner(opportunity.getOwnerId());return quoteItemMapper.selectList(Wrappers.<QuoteItem>lambdaQuery().eq(QuoteItem::getQuoteId, quoteId)); }
    private String number(String prefix) { return prefix + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + System.currentTimeMillis() % 1000000 + ThreadLocalRandom.current().nextInt(10,99); }
    private String escape(String value) { return Objects.toString(value, "").replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;"); }
    private Contract require(Long id) { Contract value = contractMapper.selectById(id); if (value == null) throw new BizException("合同不存在"); return value; }
}
