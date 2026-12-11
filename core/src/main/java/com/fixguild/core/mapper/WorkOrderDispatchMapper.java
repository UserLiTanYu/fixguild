package com.fixguild.core.mapper;

import com.fixguild.core.entity.WorkOrderDispatchEntity;
import com.mybatisflex.core.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

/**
 * 派工记录 Mapper。
 *
 * @author litanyu
 * @since 2026-11-30
 */
@Mapper
public interface WorkOrderDispatchMapper extends BaseMapper<WorkOrderDispatchEntity> {

    /**
     * 技师接单时更新待接单派工记录为已接单。
     *
     * @param tenantId       租户编码
     * @param orderId        工单主键
     * @param technicianId   技师主键
     * @param pendingStatus  待接单状态编码
     * @param acceptedStatus 已接单状态编码
     * @param acceptTime     接单时间
     * @param updateBy       更新人
     * @param updateTime     更新时间
     * @return 影响行数
     */
    @Update("""
            UPDATE work_order_dispatch
            SET status = #{acceptedStatus},
                accept_time = #{acceptTime},
                update_by = #{updateBy},
                update_time = #{updateTime}
            WHERE tenant_id = #{tenantId}
              AND order_id = #{orderId}
              AND technician_id = #{technicianId}
              AND status = #{pendingStatus}
              AND is_delete = 0
            """)
    int markAccepted(@Param("tenantId") String tenantId,
                     @Param("orderId") Long orderId,
                     @Param("technicianId") Long technicianId,
                     @Param("pendingStatus") Integer pendingStatus,
                     @Param("acceptedStatus") Integer acceptedStatus,
                     @Param("acceptTime") LocalDateTime acceptTime,
                     @Param("updateBy") String updateBy,
                     @Param("updateTime") LocalDateTime updateTime);

    /**
     * 技师拒单时更新待接单派工记录为已拒绝并记录拒单原因。
     *
     * @param tenantId       租户编码
     * @param orderId        工单主键
     * @param technicianId   技师主键
     * @param pendingStatus  待接单状态编码
     * @param rejectedStatus 已拒绝状态编码
     * @param rejectReason   拒单原因
     * @param updateBy       更新人
     * @param updateTime     更新时间
     * @return 影响行数
     */
    @Update("""
            UPDATE work_order_dispatch
            SET status = #{rejectedStatus},
                reject_reason = #{rejectReason},
                update_by = #{updateBy},
                update_time = #{updateTime}
            WHERE tenant_id = #{tenantId}
              AND order_id = #{orderId}
              AND technician_id = #{technicianId}
              AND status = #{pendingStatus}
              AND is_delete = 0
            """)
    int markRejected(@Param("tenantId") String tenantId,
                     @Param("orderId") Long orderId,
                     @Param("technicianId") Long technicianId,
                     @Param("pendingStatus") Integer pendingStatus,
                     @Param("rejectedStatus") Integer rejectedStatus,
                     @Param("rejectReason") String rejectReason,
                     @Param("updateBy") String updateBy,
                     @Param("updateTime") LocalDateTime updateTime);

    /**
     * 工单取消时将未终结的派工记录标记为已取消。
     *
     * @param tenantId       租户编码
     * @param orderId        工单主键
     * @param canceledStatus 已取消状态编码
     * @param pendingStatus  待接单状态编码
     * @param acceptedStatus 已接单状态编码
     * @param updateBy       更新人
     * @param updateTime     更新时间
     * @return 影响行数
     */
    @Update("""
            UPDATE work_order_dispatch
            SET status = #{canceledStatus},
                update_by = #{updateBy},
                update_time = #{updateTime}
            WHERE tenant_id = #{tenantId}
              AND order_id = #{orderId}
              AND status IN (#{pendingStatus}, #{acceptedStatus})
              AND is_delete = 0
            """)
    int cancelActiveDispatches(@Param("tenantId") String tenantId,
                               @Param("orderId") Long orderId,
                               @Param("canceledStatus") Integer canceledStatus,
                               @Param("pendingStatus") Integer pendingStatus,
                               @Param("acceptedStatus") Integer acceptedStatus,
                               @Param("updateBy") String updateBy,
                               @Param("updateTime") LocalDateTime updateTime);
}
