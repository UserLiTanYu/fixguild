package com.fixguild.core.mapper;

import com.fixguild.core.entity.WorkOrderCommandEntity;
import com.mybatisflex.core.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 工单请求幂等记录 Mapper。
 *
 * @author litanyu
 * @since 2026-11-30
 */
@Mapper
public interface WorkOrderCommandMapper extends BaseMapper<WorkOrderCommandEntity> {
}
