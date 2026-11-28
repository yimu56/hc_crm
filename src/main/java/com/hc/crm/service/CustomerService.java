package com.hc.crm.service;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.hc.crm.domain.*;
import java.util.*;
/** 客户、联系人、协作人与客户 360 服务。 */
public interface CustomerService {
    IPage<Customer> page(long current, long size, String keyword, String level, Long ownerId);
    Customer create(Customer customer); Customer update(Long id, Customer customer); Customer get(Long id); void delete(Long id);
    Contact saveContact(Contact contact); void deleteContact(Long id); List<Contact> contacts(Long customerId);
    void addCollaborator(Long customerId, Long userId);
    Map<String, Object> view360(Long id);
}
