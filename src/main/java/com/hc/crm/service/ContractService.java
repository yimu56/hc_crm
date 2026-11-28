package com.hc.crm.service;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.hc.crm.domain.*;
import java.util.List;
/** 合同和模板化报价单服务。 */
public interface ContractService {
    IPage<Contract> page(long current, long size, String keyword, String status, Long customerId);
    Contract create(Contract contract); Contract update(Long id, Contract contract); Contract get(Long id); void delete(Long id);
    String saveAttachment(Long id, String originalFilename, byte[] bytes);
    Quote generateQuote(Long opportunityId); List<Quote> quotes(Long opportunityId); List<QuoteItem> quoteItems(Long quoteId);
}
