package com.fixguild.core.controller.tenant;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.fixguild.common.domain.CommonResponse;
import com.fixguild.common.domain.PageResult;
import com.fixguild.core.param.CoreUidParam;
import com.fixguild.core.param.CustomerCreateParam;
import com.fixguild.core.param.CustomerPageParam;
import com.fixguild.core.param.CustomerUpdateParam;
import com.fixguild.core.service.tenant.TenantCustomerService;
import com.fixguild.core.vo.CustomerVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 租户端客户管理接口。
 *
 * @author litanyu
 * @since 2026-12-07
 */
@RestController
@RequestMapping("/tenant/api/customer")
@RequiredArgsConstructor
@Tag(name = "租户端-客户管理")
public class TenantCustomerController {

    /** 客户管理服务。 */
    private final TenantCustomerService tenantCustomerService;

    /**
     * 客户分页。
     *
     * @param param 分页与筛选参数
     * @return 客户分页结果
     */
    @PostMapping("/page")
    @Operation(summary = "客户分页")
    @SaCheckPermission("tenant:customer:page")
    public CommonResponse<PageResult<CustomerVO>> page(@Valid @RequestBody CustomerPageParam param) {
        return CommonResponse.ok(tenantCustomerService.page(param));
    }

    /**
     * 新增客户。
     *
     * @param param 新增参数
     * @return 客户业务 ID
     */
    @PostMapping("/create")
    @Operation(summary = "新增客户")
    @SaCheckPermission("tenant:customer:create")
    public CommonResponse<String> create(@Valid @RequestBody CustomerCreateParam param) {
        return CommonResponse.ok(tenantCustomerService.create(param));
    }

    /**
     * 编辑客户。
     *
     * @param param 编辑参数
     * @return 统一响应
     */
    @PostMapping("/update")
    @Operation(summary = "编辑客户")
    @SaCheckPermission("tenant:customer:update")
    public CommonResponse<Void> update(@Valid @RequestBody CustomerUpdateParam param) {
        tenantCustomerService.update(param);
        return CommonResponse.ok();
    }

    /**
     * 客户详情。
     *
     * @param param 业务 ID 参数
     * @return 客户详情
     */
    @PostMapping("/detail")
    @Operation(summary = "客户详情")
    @SaCheckPermission("tenant:customer:detail")
    public CommonResponse<CustomerVO> detail(@Valid @RequestBody CoreUidParam param) {
        return CommonResponse.ok(tenantCustomerService.detail(param.getUid()));
    }
}
