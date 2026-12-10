package com.fixguild.core.service.tenant;

import com.fixguild.common.domain.PageResult;
import com.fixguild.common.exception.BusinessException;
import com.fixguild.core.param.CustomerCreateParam;
import com.fixguild.core.param.CustomerPageParam;
import com.fixguild.core.param.CustomerUpdateParam;
import com.fixguild.core.vo.CustomerVO;

/**
 * 租户端客户档案管理服务。
 *
 * <p>严格限定在当前登录租户范围内操作，所有写方法在事务内完成。</p>
 *
 * @author litanyu
 * @since 2026-12-07
 */
public interface TenantCustomerService {

    /**
     * 客户分页查询。
     *
     * @param param 分页与筛选参数
     * @return 客户分页结果
     */
    PageResult<CustomerVO> page(CustomerPageParam param);

    /**
     * 新增客户。
     *
     * @param param 新增参数
     * @return 客户业务 ID
     * @throws BusinessException 客户编码在当前租户下重复时抛出 409
     */
    String create(CustomerCreateParam param);

    /**
     * 编辑客户。
     *
     * @param param 编辑参数
     * @throws BusinessException 客户不存在时抛出 404，参数非法时抛出 400
     */
    void update(CustomerUpdateParam param);

    /**
     * 查询客户详情。
     *
     * @param uid 客户业务 ID
     * @return 客户详情
     * @throws BusinessException 客户不存在或不属于当前租户时抛出 404
     */
    CustomerVO detail(String uid);
}
