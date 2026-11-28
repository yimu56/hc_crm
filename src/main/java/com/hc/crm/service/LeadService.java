package com.hc.crm.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.hc.crm.domain.*;
import org.springframework.web.multipart.MultipartFile;
import java.util.*;

/** 线索全生命周期服务。 */
public interface LeadService {
    IPage<Lead> page(long current, long size, String keyword, String status, Long ownerId);
    Lead create(Lead lead);
    Lead update(Long id, Lead lead);
    Lead get(Long id);
    void delete(Long id);
    Map<String, Object> duplicates(String companyName, String phone, Long excludeId);
    void assign(List<Long> ids, Long ownerId);
    Follow follow(Long id, Follow follow);
    ConversionResult convert(Long id, Long ownerId);
    Map<String, Object> importFile(MultipartFile file);
    byte[] exportFile(String format);
    List<LeadFieldMapping> mappings();
    record ConversionResult(Customer customer, Contact contact, Opportunity opportunity) {}
}
