package com.fixguild.core.service.tenant;

import com.fixguild.common.domain.PageResult;
import com.fixguild.common.exception.BusinessException;
import com.fixguild.core.param.EquipmentCreateParam;
import com.fixguild.core.param.EquipmentPageParam;
import com.fixguild.core.param.EquipmentUpdateParam;
import com.fixguild.core.vo.EquipmentVO;

/**
 * 租户端设备档案管理服务。
 *
 * <p>严格限定在当前登录租户范围内操作，校验所属客户归属同一租户。</p>
 *
 * @author litanyu
 * @since 2026-12-07
 */
public interface TenantEquipmentService {

    /**
     * 设备分页查询。
     *
     * @param param 分页与筛选参数
     * @return 设备分页结果
     */
    PageResult<EquipmentVO> page(EquipmentPageParam param);

    /**
     * 新增设备。
     *
     * @param param 新增参数
     * @return 设备业务 ID
     * @throws BusinessException 客户不存在抛出 404，编码重复抛出 409，状态或日期非法抛出 400
     */
    String create(EquipmentCreateParam param);

    /**
     * 编辑设备。
     *
     * @param param 编辑参数
     * @throws BusinessException 设备或目标客户不存在抛出 404，参数非法抛出 400
     */
    void update(EquipmentUpdateParam param);

    /**
     * 查询设备详情。
     *
     * @param uid 设备业务 ID
     * @return 设备详情
     * @throws BusinessException 设备不存在或不属于当前租户时抛出 404
     */
    EquipmentVO detail(String uid);
}
