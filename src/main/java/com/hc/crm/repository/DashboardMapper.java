package com.hc.crm.repository;
import org.apache.ibatis.annotations.*;
import java.time.LocalDateTime;
import java.util.*;
/** 跨业务域统计查询。 */
@Mapper public interface DashboardMapper {
    Map<String,Object> summary(@Param("start") LocalDateTime start,@Param("end") LocalDateTime end,@Param("ownerId") Long ownerId);
    List<Map<String,Object>> funnel(@Param("ownerId") Long ownerId);
}
