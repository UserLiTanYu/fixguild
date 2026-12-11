package com.fixguild.core.mapper;

import com.fixguild.core.entity.WorkOrderCommandEntity;
import com.mybatisflex.core.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

/**
 * 工单请求幂等记录 Mapper。
 *
 * @author litanyu
 * @since 2026-11-30
 */
@Mapper
public interface WorkOrderCommandMapper extends BaseMapper<WorkOrderCommandEntity> {

    /**
     * 原子抢占失败记录以允许同 requestId 重试。
     *
     * @param id               幂等记录主键
     * @param tenantId         租户编码
     * @param processingStatus 处理中状态编码
     * @param failedStatus     失败状态编码
     * @param updateTime       更新时间
     * @return 影响行数，1 表示抢占成功，0 表示已被其他并发请求抢占
     */
    @Update("""
            UPDATE work_order_command
            SET status = #{processingStatus},
                error_msg = NULL,
                update_time = #{updateTime}
            WHERE id = #{id}
              AND tenant_id = #{tenantId}
              AND status = #{failedStatus}
            """)
    int claimRetryIfFailed(@Param("id") Long id,
                           @Param("tenantId") String tenantId,
                           @Param("processingStatus") Integer processingStatus,
                           @Param("failedStatus") Integer failedStatus,
                           @Param("updateTime") LocalDateTime updateTime);

    /**
     * 标记命令执行成功并保存结果快照。
     *
     * @param id         幂等记录主键
     * @param tenantId   租户编码
     * @param status     成功状态编码
     * @param orderId    关联工单主键
     * @param resultJson 结果快照 JSON，无返回体时传 null 以兼容 MySQL JSON 列
     * @param updateTime 更新时间
     * @return 影响行数
     */
    @Update("""
            UPDATE work_order_command
            SET status = #{status},
                order_id = #{orderId},
                result_json = #{resultJson},
                error_msg = NULL,
                update_time = #{updateTime}
            WHERE id = #{id}
              AND tenant_id = #{tenantId}
            """)
    int markSuccess(@Param("id") Long id,
                    @Param("tenantId") String tenantId,
                    @Param("status") Integer status,
                    @Param("orderId") Long orderId,
                    @Param("resultJson") String resultJson,
                    @Param("updateTime") LocalDateTime updateTime);

    /**
     * 标记命令执行失败并记录失败原因。
     *
     * @param id         幂等记录主键
     * @param tenantId   租户编码
     * @param status     失败状态编码
     * @param errorMsg   失败原因
     * @param updateTime 更新时间
     * @return 影响行数
     */
    @Update("""
            UPDATE work_order_command
            SET status = #{status},
                error_msg = #{errorMsg},
                update_time = #{updateTime}
            WHERE id = #{id}
              AND tenant_id = #{tenantId}
            """)
    int markFailed(@Param("id") Long id,
                   @Param("tenantId") String tenantId,
                   @Param("status") Integer status,
                   @Param("errorMsg") String errorMsg,
                   @Param("updateTime") LocalDateTime updateTime);
}
