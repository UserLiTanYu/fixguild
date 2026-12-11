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

    /**
     * 乐观锁派单：PENDING -> ASSIGNED。
     *
     * @param id             工单主键
     * @param tenantId       租户编码
     * @param version        期望版本号
     * @param fromStatus     期望来源状态
     * @param targetStatus   目标状态
     * @param technicianId   被派技师主键
     * @param technicianName 被派技师姓名
     * @param dispatcherId   派单人主键
     * @param assignTime     派单时间
     * @param updateBy       更新人
     * @param updateTime     更新时间
     * @return 影响行数，0 表示并发冲突或状态已变更
     */
    @Update("""
            UPDATE work_order
            SET status = #{targetStatus},
                technician_id = #{technicianId},
                technician_name = #{technicianName},
                dispatcher_id = #{dispatcherId},
                assign_time = #{assignTime},
                version = version + 1,
                update_by = #{updateBy},
                update_time = #{updateTime}
            WHERE id = #{id}
              AND tenant_id = #{tenantId}
              AND version = #{version}
              AND status = #{fromStatus}
              AND is_delete = 0
            """)
    int assignWithOptimisticLock(@Param("id") Long id,
                                 @Param("tenantId") String tenantId,
                                 @Param("version") Integer version,
                                 @Param("fromStatus") String fromStatus,
                                 @Param("targetStatus") String targetStatus,
                                 @Param("technicianId") Long technicianId,
                                 @Param("technicianName") String technicianName,
                                 @Param("dispatcherId") Long dispatcherId,
                                 @Param("assignTime") LocalDateTime assignTime,
                                 @Param("updateBy") String updateBy,
                                 @Param("updateTime") LocalDateTime updateTime);

    /**
     * 乐观锁接单：ASSIGNED -> ACCEPTED，强制校验当前技师归属。
     *
     * @param id           工单主键
     * @param tenantId     租户编码
     * @param technicianId 当前技师主键
     * @param version      期望版本号
     * @param fromStatus   期望来源状态
     * @param targetStatus 目标状态
     * @param acceptTime   接单时间
     * @param updateBy     更新人
     * @param updateTime   更新时间
     * @return 影响行数
     */
    @Update("""
            UPDATE work_order
            SET status = #{targetStatus},
                accept_time = #{acceptTime},
                version = version + 1,
                update_by = #{updateBy},
                update_time = #{updateTime}
            WHERE id = #{id}
              AND tenant_id = #{tenantId}
              AND technician_id = #{technicianId}
              AND version = #{version}
              AND status = #{fromStatus}
              AND is_delete = 0
            """)
    int acceptWithOptimisticLock(@Param("id") Long id,
                                 @Param("tenantId") String tenantId,
                                 @Param("technicianId") Long technicianId,
                                 @Param("version") Integer version,
                                 @Param("fromStatus") String fromStatus,
                                 @Param("targetStatus") String targetStatus,
                                 @Param("acceptTime") LocalDateTime acceptTime,
                                 @Param("updateBy") String updateBy,
                                 @Param("updateTime") LocalDateTime updateTime);

    /**
     * 乐观锁拒单：ASSIGNED -> PENDING，强制校验当前技师归属并清空指派信息。
     *
     * @param id           工单主键
     * @param tenantId     租户编码
     * @param technicianId 当前技师主键
     * @param version      期望版本号
     * @param fromStatus   期望来源状态
     * @param targetStatus 目标状态
     * @param updateBy     更新人
     * @param updateTime   更新时间
     * @return 影响行数
     */
    @Update("""
            UPDATE work_order
            SET status = #{targetStatus},
                technician_id = NULL,
                technician_name = NULL,
                dispatcher_id = NULL,
                assign_time = NULL,
                version = version + 1,
                update_by = #{updateBy},
                update_time = #{updateTime}
            WHERE id = #{id}
              AND tenant_id = #{tenantId}
              AND technician_id = #{technicianId}
              AND version = #{version}
              AND status = #{fromStatus}
              AND is_delete = 0
            """)
    int rejectWithOptimisticLock(@Param("id") Long id,
                                 @Param("tenantId") String tenantId,
                                 @Param("technicianId") Long technicianId,
                                 @Param("version") Integer version,
                                 @Param("fromStatus") String fromStatus,
                                 @Param("targetStatus") String targetStatus,
                                 @Param("updateBy") String updateBy,
                                 @Param("updateTime") LocalDateTime updateTime);

    /**
     * 乐观锁开始处理：ACCEPTED -> IN_PROGRESS，强制校验当前技师归属。
     *
     * @param id           工单主键
     * @param tenantId     租户编码
     * @param technicianId 当前技师主键
     * @param version      期望版本号
     * @param fromStatus   期望来源状态
     * @param targetStatus 目标状态
     * @param startTime    开始处理时间
     * @param updateBy     更新人
     * @param updateTime   更新时间
     * @return 影响行数
     */
    @Update("""
            UPDATE work_order
            SET status = #{targetStatus},
                start_time = #{startTime},
                version = version + 1,
                update_by = #{updateBy},
                update_time = #{updateTime}
            WHERE id = #{id}
              AND tenant_id = #{tenantId}
              AND technician_id = #{technicianId}
              AND version = #{version}
              AND status = #{fromStatus}
              AND is_delete = 0
            """)
    int startWithOptimisticLock(@Param("id") Long id,
                                @Param("tenantId") String tenantId,
                                @Param("technicianId") Long technicianId,
                                @Param("version") Integer version,
                                @Param("fromStatus") String fromStatus,
                                @Param("targetStatus") String targetStatus,
                                @Param("startTime") LocalDateTime startTime,
                                @Param("updateBy") String updateBy,
                                @Param("updateTime") LocalDateTime updateTime);

    /**
     * 乐观锁完工：IN_PROGRESS -> COMPLETED，强制校验当前技师归属。
     *
     * @param id           工单主键
     * @param tenantId     租户编码
     * @param technicianId 当前技师主键
     * @param version      期望版本号
     * @param fromStatus   期望来源状态
     * @param targetStatus 目标状态
     * @param finishTime   完工时间
     * @param finishRemark 完工说明
     * @param updateBy     更新人
     * @param updateTime   更新时间
     * @return 影响行数
     */
    @Update("""
            UPDATE work_order
            SET status = #{targetStatus},
                finish_time = #{finishTime},
                finish_remark = #{finishRemark},
                version = version + 1,
                update_by = #{updateBy},
                update_time = #{updateTime}
            WHERE id = #{id}
              AND tenant_id = #{tenantId}
              AND technician_id = #{technicianId}
              AND version = #{version}
              AND status = #{fromStatus}
              AND is_delete = 0
            """)
    int completeWithOptimisticLock(@Param("id") Long id,
                                   @Param("tenantId") String tenantId,
                                   @Param("technicianId") Long technicianId,
                                   @Param("version") Integer version,
                                   @Param("fromStatus") String fromStatus,
                                   @Param("targetStatus") String targetStatus,
                                   @Param("finishTime") LocalDateTime finishTime,
                                   @Param("finishRemark") String finishRemark,
                                   @Param("updateBy") String updateBy,
                                   @Param("updateTime") LocalDateTime updateTime);

    /**
     * 乐观锁确认完工：COMPLETED -> CONFIRMED。
     *
     * @param id           工单主键
     * @param tenantId     租户编码
     * @param version      期望版本号
     * @param fromStatus   期望来源状态
     * @param targetStatus 目标状态
     * @param confirmTime  确认时间
     * @param updateBy     更新人
     * @param updateTime   更新时间
     * @return 影响行数
     */
    @Update("""
            UPDATE work_order
            SET status = #{targetStatus},
                confirm_time = #{confirmTime},
                version = version + 1,
                update_by = #{updateBy},
                update_time = #{updateTime}
            WHERE id = #{id}
              AND tenant_id = #{tenantId}
              AND version = #{version}
              AND status = #{fromStatus}
              AND is_delete = 0
            """)
    int confirmWithOptimisticLock(@Param("id") Long id,
                                  @Param("tenantId") String tenantId,
                                  @Param("version") Integer version,
                                  @Param("fromStatus") String fromStatus,
                                  @Param("targetStatus") String targetStatus,
                                  @Param("confirmTime") LocalDateTime confirmTime,
                                  @Param("updateBy") String updateBy,
                                  @Param("updateTime") LocalDateTime updateTime);

    /**
     * 乐观锁取消工单：非终态 -> CANCELED。
     *
     * @param id           工单主键
     * @param tenantId     租户编码
     * @param version      期望版本号
     * @param fromStatus   期望来源状态
     * @param targetStatus 目标状态
     * @param cancelTime   取消时间
     * @param cancelReason 取消原因
     * @param updateBy     更新人
     * @param updateTime   更新时间
     * @return 影响行数
     */
    @Update("""
            UPDATE work_order
            SET status = #{targetStatus},
                cancel_time = #{cancelTime},
                cancel_reason = #{cancelReason},
                version = version + 1,
                update_by = #{updateBy},
                update_time = #{updateTime}
            WHERE id = #{id}
              AND tenant_id = #{tenantId}
              AND version = #{version}
              AND status = #{fromStatus}
              AND is_delete = 0
            """)
    int cancelWithOptimisticLock(@Param("id") Long id,
                                 @Param("tenantId") String tenantId,
                                 @Param("version") Integer version,
                                 @Param("fromStatus") String fromStatus,
                                 @Param("targetStatus") String targetStatus,
                                 @Param("cancelTime") LocalDateTime cancelTime,
                                 @Param("cancelReason") String cancelReason,
                                 @Param("updateBy") String updateBy,
                                 @Param("updateTime") LocalDateTime updateTime);

    /**
     * 乐观锁返工：COMPLETED -> IN_PROGRESS，清空 finish_time。
     *
     * @param id           工单主键
     * @param tenantId     租户编码
     * @param version      期望版本号
     * @param fromStatus   期望来源状态
     * @param targetStatus 目标状态
     * @param updateBy     更新人
     * @param updateTime   更新时间
     * @return 影响行数
     */
    @Update("""
            UPDATE work_order
            SET status = #{targetStatus},
                finish_time = NULL,
                version = version + 1,
                update_by = #{updateBy},
                update_time = #{updateTime}
            WHERE id = #{id}
              AND tenant_id = #{tenantId}
              AND version = #{version}
              AND status = #{fromStatus}
              AND is_delete = 0
            """)
    int reopenWithOptimisticLock(@Param("id") Long id,
                                 @Param("tenantId") String tenantId,
                                 @Param("version") Integer version,
                                 @Param("fromStatus") String fromStatus,
                                 @Param("targetStatus") String targetStatus,
                                 @Param("updateBy") String updateBy,
                                 @Param("updateTime") LocalDateTime updateTime);
}
