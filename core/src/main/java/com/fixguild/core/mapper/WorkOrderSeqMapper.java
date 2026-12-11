package com.fixguild.core.mapper;

import com.fixguild.core.entity.WorkOrderSeqEntity;
import com.mybatisflex.core.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 工单号序列 Mapper。
 *
 * @author litanyu
 * @since 2026-11-30
 */
@Mapper
public interface WorkOrderSeqMapper extends BaseMapper<WorkOrderSeqEntity> {

    /**
     * 按租户与日期加行锁查询序列记录，用于并发分配工单号。
     *
     * @param tenantId 租户编码
     * @param seqDate  序列日期
     * @return 序列实体，不存在时返回 null
     */
    @Select("""
            SELECT id,
                   tenant_id AS tenantId,
                   seq_date AS seqDate,
                   current_value AS currentValue,
                   update_time AS updateTime
            FROM work_order_seq
            WHERE tenant_id = #{tenantId}
              AND seq_date = #{seqDate}
            FOR UPDATE
            """)
    WorkOrderSeqEntity selectForUpdate(@Param("tenantId") String tenantId,
                                       @Param("seqDate") LocalDate seqDate);

    /**
     * 更新序列当前值。
     *
     * @param id           主键 ID
     * @param tenantId     租户编码
     * @param currentValue 最新序号
     * @param updateTime   更新时间
     * @return 影响行数
     */
    @Update("""
            UPDATE work_order_seq
            SET current_value = #{currentValue},
                update_time = #{updateTime}
            WHERE id = #{id}
              AND tenant_id = #{tenantId}
            """)
    int updateCurrentValue(@Param("id") Long id,
                           @Param("tenantId") String tenantId,
                           @Param("currentValue") Integer currentValue,
                           @Param("updateTime") LocalDateTime updateTime);
}
