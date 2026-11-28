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
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

/** 回款实现，合同锁控制计划总额，计划锁控制实际到账。 */
@Service
@RequiredArgsConstructor
public class PaymentServiceImpl implements PaymentService {
    private final PaymentPlanMapper planMapper; private final PaymentRecordMapper recordMapper; private final ContractMapper contractMapper;
    private final CustomerMapper customerMapper; private final InvoiceTitleMapper titleMapper; private final InvoiceRecordMapper invoiceMapper; private final WebhookService webhookService;
    @Override public IPage<PaymentPlan> plans(long current,long size,Long contractId,String status) {
        refreshOverdue(); List<Long> scope=contractScope(contractId);if(scope!=null&&scope.isEmpty())return emptyPage(current,size);
        LambdaQueryWrapper<PaymentPlan> query=Wrappers.<PaymentPlan>lambdaQuery().in(scope!=null,PaymentPlan::getContractId,scope).eq(status!=null&&!status.isBlank(),PaymentPlan::getStatus,status).orderByAsc(PaymentPlan::getDueDate);
        return planMapper.selectPage(new Page<>(current,size),query);
    }
    @Override @Transactional public PaymentPlan createPlan(PaymentPlan plan) {
        Contract contract=lockContract(plan.getContractId());validatePlanTotal(contract,plan.getAmount(),null);
        plan.setId(null);plan.setReceivedAmount(BigDecimal.ZERO);plan.setStatus(plan.getDueDate().isBefore(LocalDate.now())?"OVERDUE":"PENDING");planMapper.insert(plan);return plan;
    }
    @Override @Transactional public PaymentPlan updatePlan(Long id,PaymentPlan input) {
        PaymentPlan old=planMapper.lockById(id);if(old==null)throw new BizException("回款计划不存在");
        Contract contract=lockContract(old.getContractId());
        if(old.getReceivedAmount().signum()>0)throw new BizException("已有到账记录的计划不能修改");
        input.setId(id);input.setContractId(old.getContractId());input.setReceivedAmount(null);input.setStatus(null);
        validatePlanTotal(contract,input.getAmount(),id);planMapper.updateById(input);return planMapper.selectById(id);
    }
    @Override public void deletePlan(Long id) { PaymentPlan old=require(id);authorizeContract(old.getContractId());if(old.getReceivedAmount().signum()>0)throw new BizException("已有到账记录的计划不能删除");planMapper.deleteById(id); }
    @Override @Transactional public PaymentRecord receive(PaymentRecord record) {
        PaymentPlan plan=planMapper.lockById(record.getPlanId());if(plan==null)throw new BizException("回款计划不存在");authorizeContract(plan.getContractId());
        BigDecimal remaining=plan.getAmount().subtract(plan.getReceivedAmount());if(record.getAmount().compareTo(remaining)>0)throw new BizException("到账金额超过计划剩余金额，剩余可收 "+remaining);
        record.setId(null);record.setContractId(plan.getContractId());recordMapper.insert(record);plan.setReceivedAmount(plan.getReceivedAmount().add(record.getAmount()));plan.setStatus(plan.getReceivedAmount().compareTo(plan.getAmount())>=0?"SETTLED":"PARTIAL");planMapper.updateById(plan);
        webhookService.publish("payment.received",Map.of("paymentId",record.getId(),"contractId",plan.getContractId(),"planId",plan.getId(),"amount",record.getAmount()));return record;
    }
    @Override public List<PaymentRecord> records(Long contractId) {
        List<Long> scope=contractScope(contractId);if(scope!=null&&scope.isEmpty())return List.of();
        return recordMapper.selectList(Wrappers.<PaymentRecord>lambdaQuery().in(scope!=null,PaymentRecord::getContractId,scope).orderByDesc(PaymentRecord::getPaidAt));
    }
    @Override @Scheduled(cron="0 10 0 * * *") public void refreshOverdue() { List<PaymentPlan> list=planMapper.selectList(Wrappers.<PaymentPlan>lambdaQuery().lt(PaymentPlan::getDueDate,LocalDate.now()).eq(PaymentPlan::getStatus,"PENDING"));for(PaymentPlan plan:list){plan.setStatus("OVERDUE");planMapper.updateById(plan);} }
    @Override public InvoiceTitle saveTitle(InvoiceTitle title) {
        if(title.getId()!=null){InvoiceTitle old=titleMapper.selectById(title.getId());if(old==null)throw new BizException("发票抬头不存在");Customer oldCustomer=customerMapper.selectById(old.getCustomerId());if(oldCustomer==null)throw new BizException("原客户不存在");DataScopes.verifyOwner(oldCustomer.getOwnerId());}
        Customer customer=customerMapper.selectById(title.getCustomerId());if(customer==null)throw new BizException("客户不存在");DataScopes.verifyOwner(customer.getOwnerId());
        if(title.getId()==null)titleMapper.insert(title);else titleMapper.updateById(title);return title;
    }
    @Override public List<InvoiceTitle> titles(Long customerId) {
        List<Long> scope=customerScope(customerId);if(scope!=null&&scope.isEmpty())return List.of();
        return titleMapper.selectList(Wrappers.<InvoiceTitle>lambdaQuery().in(scope!=null,InvoiceTitle::getCustomerId,scope).orderByDesc(InvoiceTitle::getId));
    }
    @Override public InvoiceRecord saveInvoice(InvoiceRecord invoice) {
        if(invoice.getId()!=null){InvoiceRecord old=invoiceMapper.selectById(invoice.getId());if(old==null)throw new BizException("开票记录不存在");Contract oldContract=contractMapper.selectById(old.getContractId());if(oldContract==null)throw new BizException("原合同不存在");DataScopes.verifyOwner(oldContract.getOwnerId());}
        Contract contract=contractMapper.selectById(invoice.getContractId());if(contract==null)throw new BizException("合同不存在");DataScopes.verifyOwner(contract.getOwnerId());
        InvoiceTitle title=titleMapper.selectById(invoice.getTitleId());if(title==null)throw new BizException("发票抬头不存在");if(!contract.getCustomerId().equals(title.getCustomerId()))throw new BizException("发票抬头与合同客户不一致");
        if("ISSUED".equals(invoice.getStatus())&&invoice.getIssuedAt()==null)invoice.setIssuedAt(LocalDateTime.now());if(invoice.getId()==null)invoiceMapper.insert(invoice);else invoiceMapper.updateById(invoice);return invoice;
    }
    @Override public List<InvoiceRecord> invoices(Long contractId) {
        List<Long> scope=contractScope(contractId);if(scope!=null&&scope.isEmpty())return List.of();
        return invoiceMapper.selectList(Wrappers.<InvoiceRecord>lambdaQuery().in(scope!=null,InvoiceRecord::getContractId,scope).orderByDesc(InvoiceRecord::getId));
    }
    private Contract lockContract(Long id){Contract contract=contractMapper.lockById(id);if(contract==null)throw new BizException("合同不存在");DataScopes.verifyOwner(contract.getOwnerId());return contract;}
    private void validatePlanTotal(Contract contract,BigDecimal amount,Long excludeId){
        if(amount==null||amount.signum()<=0)throw new BizException("回款计划金额必须大于零");
        BigDecimal used=planMapper.selectList(Wrappers.<PaymentPlan>lambdaQuery().eq(PaymentPlan::getContractId,contract.getId()).ne(excludeId!=null,PaymentPlan::getId,excludeId)).stream().map(PaymentPlan::getAmount).reduce(BigDecimal.ZERO,BigDecimal::add);
        if(used.add(amount).compareTo(contract.getAmount())>0)throw new BizException("回款计划总额不能超过合同金额");
    }
    private List<Long> contractScope(Long requested){
        if(requested!=null){authorizeContract(requested);return List.of(requested);}
        LoginUser user=AuthContext.current();if(user==null||!"SELF".equals(user.dataScope()))return null;
        return contractMapper.selectList(Wrappers.<Contract>lambdaQuery().eq(Contract::getOwnerId,user.id())).stream().map(Contract::getId).toList();
    }
    private List<Long> customerScope(Long requested){
        if(requested!=null){Customer customer=customerMapper.selectById(requested);if(customer==null)throw new BizException("客户不存在");DataScopes.verifyOwner(customer.getOwnerId());return List.of(requested);}
        LoginUser user=AuthContext.current();if(user==null||!"SELF".equals(user.dataScope()))return null;
        return customerMapper.selectList(Wrappers.<Customer>lambdaQuery().eq(Customer::getOwnerId,user.id())).stream().map(Customer::getId).toList();
    }
    private void authorizeContract(Long id){Contract contract=contractMapper.selectById(id);if(contract==null)throw new BizException("合同不存在");DataScopes.verifyOwner(contract.getOwnerId());}
    private PaymentPlan require(Long id){PaymentPlan value=planMapper.selectById(id);if(value==null)throw new BizException("回款计划不存在");return value;}
    private IPage<PaymentPlan> emptyPage(long current,long size){Page<PaymentPlan> page=new Page<>(current,size);page.setRecords(List.of());page.setTotal(0);return page;}
}
