package com.fixguild.core.service.tenant;

import com.fixguild.common.domain.PageResult;
import com.fixguild.common.exception.BusinessException;
import com.fixguild.core.param.TechnicianCreateParam;
import com.fixguild.core.param.TechnicianPageParam;
import com.fixguild.core.param.TechnicianStatusParam;
import com.fixguild.core.param.TechnicianUpdateParam;
import com.fixguild.core.param.TechnicianWorkloadParam;
import com.fixguild.core.vo.TechnicianVO;
import com.fixguild.core.vo.TechnicianWorkloadVO;

import java.util.List;

/**
 * 租户端技师档案管理服务。
 *
 * <p>严格限定在当前登录租户范围内操作；技师账号绑定通过 {@code IUserAccountProvider}
 * 校验同租户技师端启用账号且防止重复绑定。</p>
 *
 * @author litanyu
 * @since 2026-12-07
 */
public interface TenantTechnicianService {

    /**
     * 技师分页查询。
     *
     * @param param 分页与筛选参数
     * @return 技师分页结果
     */
    PageResult<TechnicianVO> page(TechnicianPageParam param);

    /**
     * 新增技师。
     *
     * @param param 新增参数
     * @return 技师业务 ID
     * @throws BusinessException 编码重复或账号已被绑定抛出 409，账号不存在抛出 404，参数非法抛出 400
     */
    String create(TechnicianCreateParam param);

    /**
     * 编辑技师。
     *
     * @param param 编辑参数
     * @throws BusinessException 技师或目标账号不存在抛出 404，账号冲突抛出 409，参数非法抛出 400
     */
    void update(TechnicianUpdateParam param);

    /**
     * 修改技师状态。
     *
     * @param param 状态变更参数
     * @throws BusinessException 技师不存在抛出 404，状态非法抛出 400
     */
    void changeStatus(TechnicianStatusParam param);

    /**
     * 查询当前租户技师工作量。
     *
     * @param param 筛选参数
     * @return 技师工作量列表
     */
    List<TechnicianWorkloadVO> workload(TechnicianWorkloadParam param);
}
