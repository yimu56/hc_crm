package com.hc.crm.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.hc.crm.common.BizException;
import com.hc.crm.domain.*;
import com.hc.crm.repository.*;
import com.hc.crm.security.*;
import com.hc.crm.service.*;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import java.io.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/** 线索业务实现，转化过程在同一事务中生成客户、联系人和商机。 */
@Service
@RequiredArgsConstructor
public class LeadServiceImpl implements LeadService {
    private final LeadMapper leadMapper;
    private final CustomerMapper customerMapper;
    private final ContactMapper contactMapper;
    private final OpportunityMapper opportunityMapper;
    private final FollowMapper followMapper;
    private final LeadFieldMappingMapper mappingMapper;
    private final SysConfigMapper configMapper;
    private final WebhookService webhookService;

    @Override public IPage<Lead> page(long current, long size, String keyword, String status, Long ownerId) {
        LambdaQueryWrapper<Lead> query = Wrappers.<Lead>lambdaQuery().eq(status != null && !status.isBlank(), Lead::getFollowStatus, status)
                .eq(ownerId != null, Lead::getOwnerId, ownerId)
                .and(keyword != null && !keyword.isBlank(), q -> q.like(Lead::getCompanyName, keyword).or().like(Lead::getContactName, keyword).or().like(Lead::getPhone, keyword))
                .orderByDesc(Lead::getCreatedAt);
        DataScopes.apply(query, Lead::getOwnerId);
        return leadMapper.selectPage(new Page<>(current, size), query);
    }
    @Override public Lead get(Long id) {
        Lead lead = require(id); DataScopes.verifyOwner(lead.getOwnerId()); return lead;
    }
    @Override public Lead create(Lead lead) {
        if (AuthContext.current() != null) {
            if (lead.getOwnerId() == null) lead.setOwnerId(AuthContext.userId());
            else DataScopes.verifyOwner(lead.getOwnerId());
        }
        normalize(lead);
        if (hasLeadDuplicate(lead.getCompanyName(), lead.getPhone(), null)) throw new BizException("已存在相同公司名或电话的线索");
        lead.setId(null); lead.setConvertedCustomerId(null); lead.setFollowStatus("NEW");
        try {
            leadMapper.insert(lead); return lead;
        } catch (org.springframework.dao.DuplicateKeyException e) {
            throw new BizException("已存在相同公司名或电话的线索");
        }
    }
    @Override public Lead update(Long id, Lead input) {
        Lead old = get(id);
        if ("CONVERTED".equals(old.getFollowStatus())) throw new BizException("已转化线索不能编辑");
        normalize(input);
        if (hasLeadDuplicate(input.getCompanyName(), input.getPhone(), id)) throw new BizException("已存在相同公司名或电话的线索");
        input.setId(id); input.setConvertedCustomerId(null);
        try {
            leadMapper.updateById(input); return require(id);
        } catch (org.springframework.dao.DuplicateKeyException e) {
            throw new BizException("已存在相同公司名或电话的线索");
        }
    }
    @Override @Transactional public void delete(Long id) {
        Lead lead = get(id); if ("CONVERTED".equals(lead.getFollowStatus())) throw new BizException("已转化线索不能删除");
        followMapper.delete(Wrappers.<Follow>lambdaQuery().eq(Follow::getBizType, "LEAD").eq(Follow::getBizId, id));
        leadMapper.deleteById(id);
    }

    @Override public Map<String, Object> duplicates(String companyName, String phone, Long excludeId) {
        LambdaQueryWrapper<Lead> leadQuery = Wrappers.lambdaQuery();
        leadQuery.ne(excludeId != null, Lead::getId, excludeId).and(q -> {
            if (companyName != null && !companyName.isBlank()) q.eq(Lead::getCompanyName, companyName.trim());
            if (phone != null && !phone.isBlank()) {
                if (companyName != null && !companyName.isBlank()) q.or();
                q.eq(Lead::getPhone, phone.trim());
            }
        });
        List<Lead> leads = (isBlank(companyName) && isBlank(phone)) ? List.of() : leadMapper.selectList(leadQuery);
        List<Customer> customers = isBlank(companyName) ? List.of() : customerMapper.selectList(Wrappers.<Customer>lambdaQuery().eq(Customer::getCompanyName, companyName.trim()));
        List<Contact> contacts = isBlank(phone) ? List.of() : contactMapper.selectList(Wrappers.<Contact>lambdaQuery().eq(Contact::getPhone, phone.trim()));
        // 相似公司名模糊匹配（仅用于提示，不参与创建/更新的硬拦截）
        String normalized = normalize(companyName);
        List<Lead> similarLeads = isBlank(normalized) ? List.of()
                : leadMapper.selectList(Wrappers.<Lead>lambdaQuery().ne(excludeId != null, Lead::getId, excludeId).like(Lead::getCompanyName, normalized));
        return Map.of("duplicate", !leads.isEmpty() || !customers.isEmpty() || !contacts.isEmpty() || !similarLeads.isEmpty(),
                "leads", leads, "similarLeads", similarLeads, "customers", customers, "contacts", contacts);
    }
    private int parseWinRate(String extra) {
        try { return Integer.parseInt(extra); } catch (Exception e) { return 0; }
    }
    private String normalize(String name) {
        if (name == null) return null;
        String n = name.replaceAll("[（(].*?[)）]", "").replaceAll("\\s+", "");
        n = n.replaceAll("(股份有限公司|集团有限公司|有限责任公司|有限公司|股份公司|公司|集团)", "");
        n = n.replaceFirst("^(北京|天津|上海|重庆|河北|山西|辽宁|吉林|黑龙江|江苏|浙江|安徽|福建|江西|山东|河南|湖北|湖南|广东|海南|四川|贵州|云南|陕西|甘肃|青海|台湾|内蒙古|广西|西藏|宁夏|新疆|香港|澳门|深圳|广州|杭州|南京|武汉|成都|西安|苏州|宁波|青岛|厦门|长沙|郑州|东莞|佛山|无锡|温州|合肥|福州|石家庄|哈尔滨|长春|沈阳|大连|昆明|济南|太原|南昌|贵阳|兰州|西宁|银川|乌鲁木齐)(省|市|自治区|特别行政区)?", "");
        return n;
    }
    private boolean hasLeadDuplicate(String company, String phone, Long excludeId) {
        Object value = duplicates(company, phone, excludeId).get("leads");
        return value instanceof List<?> list && !list.isEmpty();
    }
    @Override @Transactional
    public void assign(List<Long> ids, Long ownerId) {
        if (ids == null || ids.isEmpty() || ownerId == null) throw new BizException("线索和负责人不能为空");
        for (Long id : ids) {
            Lead lead = get(id); if ("CONVERTED".equals(lead.getFollowStatus())) continue;
            lead.setOwnerId(ownerId); leadMapper.updateById(lead);
        }
    }
    @Override @Transactional
    public Follow follow(Long id, Follow follow) {
        Lead lead = get(id); follow.setBizType("LEAD"); follow.setBizId(id); follow.setCreatorId(AuthContext.userId()); followMapper.insert(follow);
        if (!"CONVERTED".equals(lead.getFollowStatus())) { lead.setFollowStatus("FOLLOWING"); leadMapper.updateById(lead); }
        return follow;
    }

    @Override @Transactional
    public ConversionResult convert(Long id, Long ownerId) {
        Lead lead = leadMapper.lockById(id);
        if (lead == null) throw new BizException("线索不存在");
        DataScopes.verifyOwner(lead.getOwnerId());
        if ("CONVERTED".equals(lead.getFollowStatus()) || lead.getConvertedCustomerId() != null) throw new BizException("线索已转化，请勿重复操作");
        if (!customerMapper.selectList(Wrappers.<Customer>lambdaQuery().eq(Customer::getCompanyName, lead.getCompanyName())).isEmpty()) throw new BizException("已存在同名客户，请先执行查重并合并数据");
        Map<String, String> mappings = mappingMapper.selectList(Wrappers.<LeadFieldMapping>lambdaQuery().eq(LeadFieldMapping::getEnabled, 1))
                .stream().collect(Collectors.toMap(LeadFieldMapping::getSourceField, LeadFieldMapping::getTargetField, (a, b) -> a));
        Customer customer = new Customer(); customer.setCompanyName(lead.getCompanyName()); customer.setOwnerId(ownerId == null ? lead.getOwnerId() : ownerId);
        Contact contact = new Contact(); contact.setName(isBlank(lead.getContactName()) ? "未命名联系人" : lead.getContactName()); contact.setPhone(lead.getPhone()); contact.setEmail(lead.getEmail());
        SysConfig initialStage = configMapper.selectOne(Wrappers.<SysConfig>lambdaQuery().eq(SysConfig::getConfigType, "SALES_STAGE")
                .eq(SysConfig::getStatus, 1).notIn(SysConfig::getConfigKey, "WON", "LOST")
                .orderByAsc(SysConfig::getSortOrder).orderByAsc(SysConfig::getId).last("LIMIT 1"));
        if (initialStage == null) throw new BizException("没有可用的初始销售阶段，请先启用非赢单/输单阶段");
        int initialWinRate = parseWinRate(initialStage.getExtra());
        Opportunity opportunity = new Opportunity(); opportunity.setName((isBlank(lead.getProductInterest()) ? lead.getCompanyName() : lead.getProductInterest()) + "销售商机");
        opportunity.setAmount(BigDecimal.ZERO); opportunity.setStageCode(initialStage.getConfigKey()); opportunity.setWinRate(initialWinRate); opportunity.setForecastRate(initialWinRate); opportunity.setOwnerId(customer.getOwnerId());
        mappings.forEach((source, target) -> applyMapping(lead, source, target, customer, contact, opportunity));
        customerMapper.insert(customer);
        contact.setCustomerId(customer.getId()); contactMapper.insert(contact);
        opportunity.setCustomerId(customer.getId()); opportunityMapper.insert(opportunity);
        lead.setOwnerId(customer.getOwnerId()); lead.setFollowStatus("CONVERTED"); lead.setConvertedCustomerId(customer.getId()); leadMapper.updateById(lead);
        webhookService.publish("lead.converted", Map.of("leadId", id, "customerId", customer.getId(), "opportunityId", opportunity.getId()));
        return new ConversionResult(customer, contact, opportunity);
    }
    private void applyMapping(Lead lead, String source, String target, Customer customer, Contact contact, Opportunity opportunity) {
        Object value = switch (source) {
            case "companyName" -> lead.getCompanyName(); case "contactName" -> lead.getContactName(); case "phone" -> lead.getPhone();
            case "email" -> lead.getEmail(); case "sourceChannel" -> lead.getSourceChannel(); case "productInterest" -> lead.getProductInterest();
            case "intentionLevel" -> lead.getIntentionLevel(); case "ownerId" -> lead.getOwnerId(); default -> null;
        };
        if (value == null) return;
        switch (target) {
            case "companyName" -> customer.setCompanyName(String.valueOf(value)); case "source" -> customer.setSource(String.valueOf(value));
            case "level" -> customer.setLevel(String.valueOf(value)); case "name" -> contact.setName(String.valueOf(value));
            case "phone" -> contact.setPhone(String.valueOf(value)); case "email" -> contact.setEmail(String.valueOf(value));
            case "opportunityName" -> { if (!isBlank(String.valueOf(value))) opportunity.setName(value + "销售商机"); }
            case "ownerId" -> { Long id = Long.valueOf(value.toString()); customer.setOwnerId(id); opportunity.setOwnerId(id); }
            default -> { }
        }
    }
    @Override public List<LeadFieldMapping> mappings() { return mappingMapper.selectList(Wrappers.<LeadFieldMapping>lambdaQuery().orderByAsc(LeadFieldMapping::getId)); }

    @Override public Map<String, Object> importFile(MultipartFile file) {
        if (file == null || file.isEmpty()) throw new BizException("导入文件不能为空");
        String name = Objects.requireNonNullElse(file.getOriginalFilename(), "").toLowerCase(Locale.ROOT);
        try {
            List<Map<String, String>> rows;
            if (name.endsWith(".xlsx") || name.endsWith(".xls")) rows = readExcel(file);
            else if (name.endsWith(".csv")) rows = readCsv(file);
            else throw new BizException("仅支持 XLSX、XLS 或 CSV 文件");
            int success = 0; List<String> errors = new ArrayList<>();
            for (int i = 0; i < rows.size(); i++) {
                try { Lead lead = fromRow(rows.get(i)); create(lead); success++; }
                catch (Exception e) { if (errors.size() < 30) errors.add("第" + (i + 2) + "行：" + e.getMessage()); }
            }
            return Map.of("total", rows.size(), "success", success, "failed", rows.size() - success, "errors", errors);
        } catch (IOException e) { throw new BizException("文件读取失败"); }
    }
    private List<Map<String, String>> readExcel(MultipartFile file) throws IOException {
        try (Workbook workbook = WorkbookFactory.create(file.getInputStream())) {
            Sheet sheet = workbook.getSheetAt(0); if (sheet == null || sheet.getPhysicalNumberOfRows() < 2) return List.of();
            DataFormatter formatter = new DataFormatter(); Row header = sheet.getRow(0); List<String> names = new ArrayList<>();
            for (Cell cell : header) names.add(formatter.formatCellValue(cell).trim());
            List<Map<String, String>> rows = new ArrayList<>();
            for (int i = 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i); if (row == null) continue; Map<String, String> values = new HashMap<>();
                for (int c = 0; c < names.size(); c++) values.put(names.get(c), formatter.formatCellValue(row.getCell(c)).trim());
                rows.add(values);
            }
            return rows;
        }
    }
    private List<Map<String, String>> readCsv(MultipartFile file) throws IOException {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
            String first = reader.readLine(); if (first == null) return List.of(); if (first.startsWith("﻿")) first = first.substring(1);
            List<String> headers = parseCsv(first); List<Map<String, String>> rows = new ArrayList<>(); String line;
            while ((line = reader.readLine()) != null) { List<String> values = parseCsv(line); Map<String, String> row = new HashMap<>(); for (int i = 0; i < headers.size(); i++) row.put(headers.get(i), i < values.size() ? values.get(i) : ""); rows.add(row); }
            return rows;
        }
    }
    private List<String> parseCsv(String line) {
        List<String> result = new ArrayList<>(); StringBuilder value = new StringBuilder(); boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') { if (quoted && i + 1 < line.length() && line.charAt(i + 1) == '"') { value.append('"'); i++; } else quoted = !quoted; }
            else if (c == ',' && !quoted) { result.add(value.toString().trim()); value.setLength(0); } else value.append(c);
        }
        result.add(value.toString().trim()); return result;
    }
    private Lead fromRow(Map<String, String> row) {
        Lead lead = new Lead(); lead.setCompanyName(value(row, "companyName", "公司名称")); lead.setContactName(value(row, "contactName", "联系人"));
        lead.setPhone(value(row, "phone", "电话", "手机号")); lead.setEmail(value(row, "email", "邮箱")); lead.setSourceChannel(value(row, "sourceChannel", "来源渠道"));
        lead.setProductInterest(value(row, "productInterest", "意向产品")); lead.setIntentionLevel(value(row, "intentionLevel", "意向等级"));
        if (isBlank(lead.getCompanyName())) throw new BizException("公司名称不能为空");
        if (lead.getCompanyName().length() > 200) throw new BizException("公司名称不能超过200字");
        if (lead.getContactName() != null && lead.getContactName().length() > 100) throw new BizException("联系人不能超过100字");
        if (lead.getPhone() != null && lead.getPhone().length() > 40) throw new BizException("电话不能超过40字");
        if (lead.getEmail() != null && !lead.getEmail().isBlank()
                && !lead.getEmail().matches("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"))
            throw new BizException("邮箱格式不正确");
        return lead;
    }
    private String value(Map<String, String> row, String... names) { for (String name : names) if (row.containsKey(name)) return row.get(name); return null; }

    @Override public byte[] exportFile(String format) {
        LambdaQueryWrapper<Lead> query = Wrappers.<Lead>lambdaQuery().orderByDesc(Lead::getCreatedAt).last("LIMIT 10000"); DataScopes.apply(query, Lead::getOwnerId);
        List<Lead> leads = leadMapper.selectList(query); String[] headers = {"公司名称","联系人","电话","邮箱","来源渠道","意向产品","意向等级","跟进状态","负责人","创建时间"};
        try {
            if ("csv".equalsIgnoreCase(format)) {
                StringBuilder csv = new StringBuilder("﻿"); csv.append(String.join(",", headers)).append("\r\n");
                for (Lead lead : leads) csv.append(csvRow(lead.getCompanyName(), lead.getContactName(), lead.getPhone(), lead.getEmail(), lead.getSourceChannel(), lead.getProductInterest(), lead.getIntentionLevel(), lead.getFollowStatus(), String.valueOf(lead.getOwnerId()), String.valueOf(lead.getCreatedAt()))).append("\r\n");
                return csv.toString().getBytes(StandardCharsets.UTF_8);
            }
            try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                Sheet sheet = workbook.createSheet("线索"); Row header = sheet.createRow(0); for (int i = 0; i < headers.length; i++) header.createCell(i).setCellValue(headers[i]);
                int r = 1; for (Lead lead : leads) { Row row = sheet.createRow(r++); Object[] values = {lead.getCompanyName(),lead.getContactName(),lead.getPhone(),lead.getEmail(),lead.getSourceChannel(),lead.getProductInterest(),lead.getIntentionLevel(),lead.getFollowStatus(),lead.getOwnerId(),lead.getCreatedAt()}; for (int c = 0; c < values.length; c++) row.createCell(c).setCellValue(Objects.toString(values[c], "")); }
                for (int i = 0; i < headers.length; i++) sheet.setColumnWidth(i, 20 * 256); workbook.write(out); return out.toByteArray();
            }
        } catch (IOException e) { throw new BizException("导出文件生成失败"); }
    }
    private String csvRow(String... values) { return Arrays.stream(values).map(v -> '"' + Objects.toString(v, "").replace("\"", "\"\"") + '"').collect(Collectors.joining(",")); }
    private Lead require(Long id) { Lead lead = leadMapper.selectById(id); if (lead == null) throw new BizException("线索不存在"); return lead; }
    private void normalize(Lead lead) {
        if (lead.getCompanyName() != null) lead.setCompanyName(lead.getCompanyName().trim());
        if (lead.getPhone() != null) { String phone = lead.getPhone().trim(); lead.setPhone(phone.isEmpty() ? null : phone); }
    }
    private boolean isBlank(String value) { return value == null || value.isBlank(); }
}
