package com.fixguild.core.mapper;

import com.fixguild.core.entity.TechnicianEntity;
import com.mybatisflex.core.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

/**
 * 技师档案 Mapper。
 *
 * @author litanyu
 * @since 2026-11-30
 */
@Mapper
public interface TechnicianMapper extends BaseMapper<TechnicianEntity> {

    /**
     * 派单时原子递增技师在办工单数，仅在技师处于可接单状态且未满载时生效。
     *
     * @param id              技师主键
     * @param tenantId        租户编码
     * @param availableStatus 可接单状态编码
     * @param updateBy        更新人
     * @param updateTime      更新时间
     * @return 影响行数，0 表示状态不可接单或已达到最大并行工单数
     */
    @Update("""
            UPDATE technician
            SET current_order_count = current_order_count + 1,
                update_by = #{updateBy},
                update_time = #{updateTime}
            WHERE id = #{id}
              AND tenant_id = #{tenantId}
              AND status = #{availableStatus}
              AND current_order_count < max_order_count
              AND is_delete = 0
            """)
    int incrementOrderCountIfAvailable(@Param("id") Long id,
                                       @Param("tenantId") String tenantId,
                                       @Param("availableStatus") Integer availableStatus,
                                       @Param("updateBy") String updateBy,
                                       @Param("updateTime") LocalDateTime updateTime);

    /**
     * 返工场景恢复技师在办工单数（不因满载或忙碌状态阻断返工）。
     *
     * @param id         技师主键
     * @param tenantId   租户编码
     * @param updateBy   更新人
     * @param updateTime 更新时间
     * @return 影响行数
     */
    @Update("""
            UPDATE technician
            SET current_order_count = current_order_count + 1,
                update_by = #{updateBy},
                update_time = #{updateTime}
            WHERE id = #{id}
              AND tenant_id = #{tenantId}
              AND is_delete = 0
            """)
    int incrementOrderCountUnchecked(@Param("id") Long id,
                                     @Param("tenantId") String tenantId,
                                     @Param("updateBy") String updateBy,
                                     @Param("updateTime") LocalDateTime updateTime);

    /**
     * 拒单、完工或取消时原子递减技师在办工单数，最小保底为 0。
     *
     * @param id         技师主键
     * @param tenantId   租户编码
     * @param updateBy   更新人
     * @param updateTime 更新时间
     * @return 影响行数
     */
    @Update("""
            UPDATE technician
            SET current_order_count = CASE WHEN current_order_count > 0 THEN current_order_count - 1 ELSE 0 END,
                update_by = #{updateBy},
                update_time = #{updateTime}
            WHERE id = #{id}
              AND tenant_id = #{tenantId}
              AND is_delete = 0
            """)
    int decrementOrderCount(@Param("id") Long id,
                            @Param("tenantId") String tenantId,
                            @Param("updateBy") String updateBy,
                            @Param("updateTime") LocalDateTime updateTime);
}
