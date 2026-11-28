package com.hc.crm.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hc.crm.common.BaseEntity;
import jakarta.validation.constraints.*;
import lombok.*;
import java.time.LocalDateTime;

/** 线索、客户和商机共用的跟进记录。 */
@Data @EqualsAndHashCode(callSuper = true)
@TableName("crm_follow")
public class Follow extends BaseEntity {
    @NotBlank(message = "业务类型不能为空") private String bizType;
    @NotNull(message = "业务记录不能为空") private Long bizId;
    @NotBlank(message = "跟进方式不能为空") private String followType;
    @NotNull(message = "跟进时间不能为空") private LocalDateTime followTime;
    @NotBlank(message = "跟进内容不能为空") private String content;
    private String nextPlan;
    private Long creatorId;
}
