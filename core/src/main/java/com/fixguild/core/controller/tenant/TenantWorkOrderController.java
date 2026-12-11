package com.fixguild.core.controller.tenant;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.fixguild.common.auth.AuthConstants;
import com.fixguild.common.domain.CommonResponse;
import com.fixguild.common.domain.PageResult;
import com.fixguild.core.param.WorkOrderCreateParam;
import com.fixguild.core.param.WorkOrderPageParam;
import com.fixguild.core.param.WorkOrderUidParam;
import com.fixguild.core.param.WorkOrderUpdateParam;
import com.fixguild.core.service.tenant.TenantWorkOrderService;
import com.fixguild.core.vo.WorkOrderCreateVO;
import com.fixguild.core.vo.WorkOrderDetailVO;
import com.fixguild.core.vo.WorkOrderVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 租户端工单管理接口。
 *
 * @author litanyu
 * @since 2026-12-10
 */
@RestController
@RequestMapping("/tenant/api/work-order")
@RequiredArgsConstructor
@Tag(name = "租户端-工单管理")
public class TenantWorkOrderController {

    /** 租户端工单管理服务。 */
    private final TenantWorkOrderService tenantWorkOrderService;

    /**
     * 工单分页查询。
     *
     * @param param 分页与筛选参数
     * @return 工单分页结果
     */
    @PostMapping("/page")
    @Operation(summary = "工单分页")
    @SaCheckPermission("tenant:work-order:page")
    public CommonResponse<PageResult<WorkOrderVO>> page(@Valid @RequestBody WorkOrderPageParam param) {
        return CommonResponse.ok(tenantWorkOrderService.page(param));
    }

    /**
     * 工单详情查询。
     *
     * @param param 工单业务 ID 参数
     * @return 工单完整详情
     */
    @PostMapping("/detail")
    @Operation(summary = "工单详情", description = "返回工单主信息、客户/设备/技师档案、日志时间线、附件元数据与派工历史")
    @SaCheckPermission("tenant:work-order:detail")
    public CommonResponse<WorkOrderDetailVO> detail(@Valid @RequestBody WorkOrderUidParam param) {
        return CommonResponse.ok(tenantWorkOrderService.detail(param.getOrderUid()));
    }

    /**
     * 创建工单。
     *
     * @param param     创建参数
     * @param requestId 请求幂等 ID（Header 优先，可回退请求体 requestId）
     * @return 工单业务 ID 与工单号
     */
    @PostMapping("/create")
    @Operation(summary = "创建工单", description = "需携带 X-Request-Id 保证请求幂等")
    @SaCheckPermission("tenant:work-order:create")
    public CommonResponse<WorkOrderCreateVO> create(
            @Valid @RequestBody WorkOrderCreateParam param,
            @Parameter(description = "请求幂等 ID，重试时复用同一个值")
            @RequestHeader(value = AuthConstants.HEADER_REQUEST_ID, required = false) String requestId) {
        return CommonResponse.ok(tenantWorkOrderService.create(param, requestId));
    }

    /**
     * 编辑工单基础信息。
     *
     * @param param 编辑参数
     * @return 统一响应
     */
    @PostMapping("/update")
    @Operation(summary = "编辑工单", description = "仅允许在 PENDING 或 ASSIGNED 状态编辑")
    @SaCheckPermission("tenant:work-order:update")
    public CommonResponse<Void> update(@Valid @RequestBody WorkOrderUpdateParam param) {
        tenantWorkOrderService.update(param);
        return CommonResponse.ok();
    }
}
