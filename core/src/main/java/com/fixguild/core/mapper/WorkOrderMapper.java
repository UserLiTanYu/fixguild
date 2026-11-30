package com.fixguild.core.mapper;

import com.fixguild.core.entity.WorkOrderEntity;
import com.mybatisflex.core.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 工单 Mapper。
 *
 * @author litanyu
 * @since 2026-11-30
 */
@Mapper
public interface WorkOrderMapper extends BaseMapper<WorkOrderEntity> {
}
