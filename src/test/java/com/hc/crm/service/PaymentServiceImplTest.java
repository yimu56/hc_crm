package com.hc.crm.service;

import com.hc.crm.common.BizException;
import com.hc.crm.domain.*;
import com.hc.crm.repository.*;
import com.hc.crm.service.impl.PaymentServiceImpl;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import java.math.BigDecimal;
import java.time.*;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 验证回款计划行锁、父合同校验、超额防护和结清状态。 */
@ExtendWith(MockitoExtension.class)
class PaymentServiceImplTest {
    @InjectMocks PaymentServiceImpl service;
    @Mock PaymentPlanMapper planMapper;@Mock PaymentRecordMapper recordMapper;@Mock ContractMapper contractMapper;@Mock CustomerMapper customerMapper;
    @Mock InvoiceTitleMapper titleMapper;@Mock InvoiceRecordMapper invoiceMapper;@Mock WebhookService webhookService;
    @BeforeEach void init(){Contract contract=new Contract();contract.setId(2L);contract.setCustomerId(3L);contract.setAmount(new BigDecimal("1000"));lenient().when(contractMapper.selectById(2L)).thenReturn(contract);}
    @Test void rejectsOverpayment(){PaymentPlan plan=plan();when(planMapper.lockById(1L)).thenReturn(plan);PaymentRecord record=record("600");assertThrows(BizException.class,()->service.receive(record));verify(recordMapper,never()).insert(any(PaymentRecord.class));}
    @Test void exactPaymentSettlesPlan(){PaymentPlan plan=plan();when(planMapper.lockById(1L)).thenReturn(plan);doAnswer(x->{((PaymentRecord)x.getArgument(0)).setId(99L);return 1;}).when(recordMapper).insert(any(PaymentRecord.class));PaymentRecord record=record("500");service.receive(record);assertEquals("SETTLED",plan.getStatus());assertEquals(new BigDecimal("1000"),plan.getReceivedAmount());verify(recordMapper).insert(record);verify(webhookService).publish(eq("payment.received"),any());}
    @Test void updateCannotExceedContractTotal(){PaymentPlan old=plan();old.setReceivedAmount(BigDecimal.ZERO);PaymentPlan other=new PaymentPlan();other.setAmount(new BigDecimal("500"));when(planMapper.lockById(1L)).thenReturn(old);when(planMapper.selectList(any())).thenReturn(List.of(other));Contract locked=new Contract();locked.setId(2L);locked.setAmount(new BigDecimal("1000"));when(contractMapper.lockById(2L)).thenReturn(locked);PaymentPlan input=new PaymentPlan();input.setAmount(new BigDecimal("600"));assertThrows(BizException.class,()->service.updatePlan(1L,input));verify(planMapper,never()).updateById(any(PaymentPlan.class));}
    private PaymentPlan plan(){PaymentPlan value=new PaymentPlan();value.setId(1L);value.setContractId(2L);value.setAmount(new BigDecimal("1000"));value.setReceivedAmount(new BigDecimal("500"));value.setDueDate(LocalDate.now().plusDays(1));return value;}
    private PaymentRecord record(String amount){PaymentRecord value=new PaymentRecord();value.setPlanId(1L);value.setAmount(new BigDecimal(amount));value.setPaidAt(LocalDateTime.now());return value;}
}
