package com.hc.crm.service;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.hc.crm.domain.*;
import java.util.List;
/** 回款计划、到账与逾期状态服务。 */
public interface PaymentService {
    IPage<PaymentPlan> plans(long current,long size,Long contractId,String status);
    PaymentPlan createPlan(PaymentPlan plan); PaymentPlan updatePlan(Long id,PaymentPlan plan); void deletePlan(Long id);
    PaymentRecord receive(PaymentRecord record); List<PaymentRecord> records(Long contractId); void refreshOverdue();
    InvoiceTitle saveTitle(InvoiceTitle title); List<InvoiceTitle> titles(Long customerId);
    InvoiceRecord saveInvoice(InvoiceRecord invoice); List<InvoiceRecord> invoices(Long contractId);
}
