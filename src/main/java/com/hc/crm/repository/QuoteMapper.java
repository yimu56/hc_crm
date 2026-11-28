package com.hc.crm.repository;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hc.crm.domain.Quote;
import org.apache.ibatis.annotations.*;
@Mapper public interface QuoteMapper extends BaseMapper<Quote> {
    @Select("SELECT * FROM crm_quote WHERE id=#{id} AND deleted=0 FOR UPDATE")
    Quote lockById(Long id);
}
