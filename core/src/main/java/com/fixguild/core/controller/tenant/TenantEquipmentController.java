package com.fixguild.core.controller.tenant;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.fixguild.common.domain.CommonResponse;
import com.fixguild.common.domain.PageResult;
import com.fixguild.core.param.CoreUidParam;
import com.fixguild.core.param.EquipmentCreateParam;
import com.fixguild.core.param.EquipmentPageParam;
import com.fixguild.core.param.EquipmentUpdateParam;
import com.fixguild.core.service.tenant.TenantEquipmentService;
import com.fixguild.core.vo.EquipmentVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 租户端设备管理接口。
 *
 * @author litanyu
 * @since 2026-12-07
 */
@RestController
@RequestMapping("/tenant/api/equipment")
@RequiredArgsConstructor
@Tag(name = "租户端-设备管理")
public class TenantEquipmentController {

    /** 设备管理服务。 */
    private final TenantEquipmentService tenantEquipmentService;

    /**
     * 设备分页。
     *
     * @param param 分页与筛选参数
     * @return 设备分页结果
     */
    @PostMapping("/page")
    @Operation(summary = "设备分页")
    @SaCheckPermission("tenant:equipment:page")
    public CommonResponse<PageResult<EquipmentVO>> page(@Valid @RequestBody EquipmentPageParam param) {
        return CommonResponse.ok(tenantEquipmentService.page(param));
    }

    /**
     * 新增设备。
     *
     * @param param 新增参数
     * @return 设备业务 ID
     */
    @PostMapping("/create")
    @Operation(summary = "新增设备")
    @SaCheckPermission("tenant:equipment:create")
    public CommonResponse<String> create(@Valid @RequestBody EquipmentCreateParam param) {
        return CommonResponse.ok(tenantEquipmentService.create(param));
    }

    /**
     * 编辑设备。
     *
     * @param param 编辑参数
     * @return 统一响应
     */
    @PostMapping("/update")
    @Operation(summary = "编辑设备")
    @SaCheckPermission("tenant:equipment:update")
    public CommonResponse<Void> update(@Valid @RequestBody EquipmentUpdateParam param) {
        tenantEquipmentService.update(param);
        return CommonResponse.ok();
    }

    /**
     * 设备详情。
     *
     * @param param 业务 ID 参数
     * @return 设备详情
     */
    @PostMapping("/detail")
    @Operation(summary = "设备详情")
    @SaCheckPermission("tenant:equipment:detail")
    public CommonResponse<EquipmentVO> detail(@Valid @RequestBody CoreUidParam param) {
        return CommonResponse.ok(tenantEquipmentService.detail(param.getUid()));
    }
}
