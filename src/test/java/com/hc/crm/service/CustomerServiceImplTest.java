package com.hc.crm.service;

import com.hc.crm.common.BizException;
import com.hc.crm.domain.Customer;
import com.hc.crm.repository.*;
import com.hc.crm.security.*;
import com.hc.crm.service.impl.CustomerServiceImpl;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** 验证客户归属校验与删除时的数据完整性保护。 */
@ExtendWith(MockitoExtension.class)
class CustomerServiceImplTest {
    @InjectMocks CustomerServiceImpl service;
    @Mock CustomerMapper customerMapper; @Mock ContactMapper contactMapper; @Mock CustomerCollaboratorMapper collaboratorMapper;
    @Mock LeadMapper leadMapper; @Mock OpportunityMapper opportunityMapper; @Mock ContractMapper contractMapper;
    @Mock PaymentRecordMapper paymentMapper; @Mock FollowMapper followMapper; @Mock InvoiceTitleMapper titleMapper;
    @AfterEach void clearContext() { AuthContext.clear(); }

    @Test void createRejectsForeignOwner() {
        AuthContext.set(new LoginUser(2L, "sales_a", "销售A", Set.of(), "SELF"));
        Customer input = new Customer(); input.setCompanyName("测试客户"); input.setOwnerId(1L);
        BizException error = assertThrows(BizException.class, () -> service.create(input));
        assertEquals(403, error.getCode()); verifyNoInteractions(customerMapper);
    }

    @Test void deleteRejectsCustomerWithContract() {
        Customer customer = new Customer(); customer.setId(1L); customer.setOwnerId(2L);
        when(customerMapper.selectById(1L)).thenReturn(customer);
        when(contractMapper.selectCount(any())).thenReturn(1L);
        BizException error = assertThrows(BizException.class, () -> service.delete(1L));
        assertEquals("客户存在合同，不能删除", error.getMessage());
        verify(customerMapper, never()).deleteById(1L);
    }

    @Test void deleteRejectsCustomerWithConvertedLead() {
        Customer customer = new Customer(); customer.setId(1L); customer.setOwnerId(2L);
        when(customerMapper.selectById(1L)).thenReturn(customer);
        when(leadMapper.selectCount(any())).thenReturn(1L);
        BizException error = assertThrows(BizException.class, () -> service.delete(1L));
        assertEquals("客户存在关联线索，不能删除", error.getMessage());
        verify(customerMapper, never()).deleteById(1L);
    }

    @Test void deleteCascadesDependentRecords() {
        Customer customer = new Customer(); customer.setId(1L); customer.setOwnerId(2L);
        when(customerMapper.selectById(1L)).thenReturn(customer);
        service.delete(1L);
        verify(contactMapper).delete(any()); verify(collaboratorMapper).delete(any());
        verify(titleMapper).delete(any()); verify(followMapper).delete(any()); verify(customerMapper).deleteById(1L);
    }
}
