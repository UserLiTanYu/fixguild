package com.fixguild.core.mapper;

import com.fixguild.core.entity.WorkOrderEntity;
import com.mybatisflex.core.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

/**
 * 工单 Mapper。
 *
 * @author litanyu
 * @since 2026-11-30
 */
@Mapper
public interface WorkOrderMapper extends BaseMapper<WorkOrderEntity> {

    /**
     * 使用乐观锁更新可编辑字段，同时校验租户、版本号、当前状态与未删除标记。
     *
     * @param id          工单主键
     * @param tenantId    租户编码
     * @param version     期望版本号
     * @param status      期望当前状态
     * @param title       标题
     * @param description 问题描述
     * @param priority    优先级
     * @param expectTime  期望上门时间
     * @param remark      备注
     * @param updateBy    更新人
     * @param updateTime  更新时间
     * @return 影响行数，0 表示并发冲突或状态已变更
     */
    @Update("""
            UPDATE work_order
            SET title = #{title},
                description = #{description},
                priority = #{priority},
                expect_time = #{expectTime},
                remark = #{remark},
                version = version + 1,
                update_by = #{updateBy},
                update_time = #{updateTime}
            WHERE id = #{id}
              AND tenant_id = #{tenantId}
              AND version = #{version}
              AND status = #{status}
              AND is_delete = 0
            """)
    int updateEditableFieldsWithOptimisticLock(@Param("id") Long id,
                                               @Param("tenantId") String tenantId,
                                               @Param("version") Integer version,
                                               @Param("status") String status,
                                               @Param("title") String title,
                                               @Param("description") String description,
                                               @Param("priority") Integer priority,
                                               @Param("expectTime") LocalDateTime expectTime,
                                               @Param("remark") String remark,
                                               @Param("updateBy") String updateBy,
                                               @Param("updateTime") LocalDateTime updateTime);
}
