package com.hc.crm.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.hc.crm.common.BizException;
import com.hc.crm.domain.*;
import com.hc.crm.repository.*;
import com.hc.crm.security.*;
import com.hc.crm.service.CustomerService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

/** 客户主档和 360 聚合实现。 */
@Service
@RequiredArgsConstructor
public class CustomerServiceImpl implements CustomerService {
    private final CustomerMapper customerMapper; private final ContactMapper contactMapper; private final CustomerCollaboratorMapper collaboratorMapper;
    private final LeadMapper leadMapper; private final OpportunityMapper opportunityMapper; private final ContractMapper contractMapper;
    private final PaymentRecordMapper paymentMapper; private final FollowMapper followMapper; private final InvoiceTitleMapper titleMapper;
    @Override public IPage<Customer> page(long current, long size, String keyword, String level, Long ownerId) {
        LambdaQueryWrapper<Customer> query = Wrappers.<Customer>lambdaQuery().like(keyword != null && !keyword.isBlank(), Customer::getCompanyName, keyword)
                .eq(level != null && !level.isBlank(), Customer::getLevel, level).eq(ownerId != null, Customer::getOwnerId, ownerId).orderByDesc(Customer::getCreatedAt);
        DataScopes.apply(query, Customer::getOwnerId); return customerMapper.selectPage(new Page<>(current, size), query);
    }
    @Override public Customer get(Long id) { Customer value = require(id); DataScopes.verifyOwner(value.getOwnerId()); return value; }
    @Override public Customer create(Customer customer) {
        if (AuthContext.current() != null) {
            if (customer.getOwnerId() == null) customer.setOwnerId(AuthContext.userId());
            else DataScopes.verifyOwner(customer.getOwnerId());
        }
        if (customerMapper.selectCount(Wrappers.<Customer>lambdaQuery().eq(Customer::getCompanyName, customer.getCompanyName())) > 0) throw new BizException("已存在同名客户");
        customer.setId(null); customerMapper.insert(customer); return customer;
    }
    @Override public Customer update(Long id, Customer input) { get(id); input.setId(id); customerMapper.updateById(input); return require(id); }
    @Override @Transactional public void delete(Long id) {
        get(id);
        if (opportunityMapper.selectCount(Wrappers.<Opportunity>lambdaQuery().eq(Opportunity::getCustomerId, id)) > 0) throw new BizException("客户存在商机，不能删除");
        if (contractMapper.selectCount(Wrappers.<Contract>lambdaQuery().eq(Contract::getCustomerId, id)) > 0) throw new BizException("客户存在合同，不能删除");
        if (leadMapper.selectCount(Wrappers.<Lead>lambdaQuery().eq(Lead::getConvertedCustomerId, id)) > 0) throw new BizException("客户存在关联线索，不能删除");
        contactMapper.delete(Wrappers.<Contact>lambdaQuery().eq(Contact::getCustomerId, id));
        collaboratorMapper.delete(Wrappers.<CustomerCollaborator>lambdaQuery().eq(CustomerCollaborator::getCustomerId, id));
        titleMapper.delete(Wrappers.<InvoiceTitle>lambdaQuery().eq(InvoiceTitle::getCustomerId, id));
        followMapper.delete(Wrappers.<Follow>lambdaQuery().eq(Follow::getBizType, "CUSTOMER").eq(Follow::getBizId, id));
        customerMapper.deleteById(id);
    }
    @Override public Contact saveContact(Contact contact) {
        get(contact.getCustomerId()); if (contact.getId() == null) contactMapper.insert(contact); else contactMapper.updateById(contact); return contact;
    }
    @Override public void deleteContact(Long id) { Contact contact = contactMapper.selectById(id); if (contact == null) return; get(contact.getCustomerId()); contactMapper.deleteById(id); }
    @Override public List<Contact> contacts(Long customerId) { get(customerId); return contactMapper.selectList(Wrappers.<Contact>lambdaQuery().eq(Contact::getCustomerId, customerId).orderByAsc(Contact::getId)); }
    @Override public void addCollaborator(Long customerId, Long userId) {
        get(customerId); if (collaboratorMapper.selectCount(Wrappers.<CustomerCollaborator>lambdaQuery().eq(CustomerCollaborator::getCustomerId, customerId).eq(CustomerCollaborator::getUserId, userId)) == 0) {
            CustomerCollaborator value = new CustomerCollaborator(); value.setCustomerId(customerId); value.setUserId(userId); collaboratorMapper.insert(value);
        }
    }
    @Override public Map<String, Object> view360(Long id) {
        Customer customer = get(id); List<Opportunity> opportunities = opportunityMapper.selectList(Wrappers.<Opportunity>lambdaQuery().eq(Opportunity::getCustomerId, id));
        List<Contract> contracts = contractMapper.selectList(Wrappers.<Contract>lambdaQuery().eq(Contract::getCustomerId, id));
        List<PaymentRecord> payments = contracts.isEmpty() ? List.of() : paymentMapper.selectList(Wrappers.<PaymentRecord>lambdaQuery().in(PaymentRecord::getContractId, contracts.stream().map(Contract::getId).toList()));
        List<Lead> convertedLeads = leadMapper.selectList(Wrappers.<Lead>lambdaQuery().eq(Lead::getConvertedCustomerId, id));
        List<Long> leadIds = convertedLeads.stream().map(Lead::getId).toList();
        List<Follow> leadFollows = leadIds.isEmpty() ? List.of() : followMapper.selectList(Wrappers.<Follow>lambdaQuery().eq(Follow::getBizType, "LEAD").in(Follow::getBizId, leadIds));
        List<Follow> customerFollows = followMapper.selectList(Wrappers.<Follow>lambdaQuery().eq(Follow::getBizType, "CUSTOMER").eq(Follow::getBizId, id));
        List<Follow> allFollows = new ArrayList<>(leadFollows); allFollows.addAll(customerFollows);
        allFollows.sort(Comparator.comparing(Follow::getFollowTime).reversed());
        Map<String, Object> result = new LinkedHashMap<>(); result.put("customer", customer); result.put("contacts", contacts(id));
        result.put("collaborators", collaboratorMapper.selectList(Wrappers.<CustomerCollaborator>lambdaQuery().eq(CustomerCollaborator::getCustomerId, id)));
        result.put("leads", convertedLeads);
        result.put("opportunities", opportunities); result.put("contracts", contracts); result.put("payments", payments);
        result.put("follows", allFollows);
        result.put("opportunityAmount", opportunities.stream().map(Opportunity::getAmount).filter(Objects::nonNull).reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add));
        result.put("receivedAmount", payments.stream().map(PaymentRecord::getAmount).reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add)); return result;
    }
    private Customer require(Long id) { Customer value = customerMapper.selectById(id); if (value == null) throw new BizException("客户不存在"); return value; }
}
