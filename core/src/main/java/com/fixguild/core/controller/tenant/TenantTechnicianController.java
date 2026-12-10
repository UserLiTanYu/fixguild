package com.fixguild.core.controller.tenant;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.fixguild.common.domain.CommonResponse;
import com.fixguild.common.domain.PageResult;
import com.fixguild.core.param.TechnicianCreateParam;
import com.fixguild.core.param.TechnicianPageParam;
import com.fixguild.core.param.TechnicianStatusParam;
import com.fixguild.core.param.TechnicianUpdateParam;
import com.fixguild.core.param.TechnicianWorkloadParam;
import com.fixguild.core.service.tenant.TenantTechnicianService;
import com.fixguild.core.vo.TechnicianVO;
import com.fixguild.core.vo.TechnicianWorkloadVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 租户端技师管理接口。
 *
 * @author litanyu
 * @since 2026-12-07
 */
@RestController
@RequestMapping("/tenant/api/technician")
@RequiredArgsConstructor
@Tag(name = "租户端-技师管理")
public class TenantTechnicianController {

    /** 技师管理服务。 */
    private final TenantTechnicianService tenantTechnicianService;

    /**
     * 技师分页。
     *
     * @param param 分页与筛选参数
     * @return 技师分页结果
     */
    @PostMapping("/page")
    @Operation(summary = "技师分页")
    @SaCheckPermission("tenant:technician:page")
    public CommonResponse<PageResult<TechnicianVO>> page(@Valid @RequestBody TechnicianPageParam param) {
        return CommonResponse.ok(tenantTechnicianService.page(param));
    }

    /**
     * 新增技师。
     *
     * @param param 新增参数
     * @return 技师业务 ID
     */
    @PostMapping("/create")
    @Operation(summary = "新增技师", description = "可选择绑定同租户技师端账号")
    @SaCheckPermission("tenant:technician:create")
    public CommonResponse<String> create(@Valid @RequestBody TechnicianCreateParam param) {
        return CommonResponse.ok(tenantTechnicianService.create(param));
    }

    /**
     * 编辑技师。
     *
     * @param param 编辑参数
     * @return 统一响应
     */
    @PostMapping("/update")
    @Operation(summary = "编辑技师", description = "支持修改基础信息、绑定或解绑技师端账号")
    @SaCheckPermission("tenant:technician:update")
    public CommonResponse<Void> update(@Valid @RequestBody TechnicianUpdateParam param) {
        tenantTechnicianService.update(param);
        return CommonResponse.ok();
    }

    /**
     * 修改技师状态。
     *
     * @param param 状态变更参数
     * @return 统一响应
     */
    @PostMapping("/status")
    @Operation(summary = "技师状态变更")
    @SaCheckPermission("tenant:technician:status")
    public CommonResponse<Void> status(@Valid @RequestBody TechnicianStatusParam param) {
        tenantTechnicianService.changeStatus(param);
        return CommonResponse.ok();
    }

    /**
     * 查询技师工作量。
     *
     * @param param 筛选参数，可传空对象
     * @return 技师工作量列表
     */
    @PostMapping("/workload")
    @Operation(summary = "技师工作量统计")
    @SaCheckPermission("tenant:technician:workload")
    public CommonResponse<List<TechnicianWorkloadVO>> workload(
            @Valid @RequestBody(required = false) TechnicianWorkloadParam param) {
        return CommonResponse.ok(tenantTechnicianService.workload(param));
    }
}
