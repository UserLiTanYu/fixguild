package com.fixguild.core.controller.platform;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.fixguild.common.domain.CommonResponse;
import com.fixguild.common.domain.PageResult;
import com.fixguild.core.param.PlatformWorkOrderPageParam;
import com.fixguild.core.param.WorkOrderUidParam;
import com.fixguild.core.service.platform.PlatformWorkOrderService;
import com.fixguild.core.vo.PlatformWorkOrderDetailVO;
import com.fixguild.core.vo.PlatformWorkOrderVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 平台端全局工单监管接口。
 *
 * <p>跨租户只读查询统一校验平台端权限并在服务层记录跨租户查询审计日志。</p>
 *
 * @author litanyu
 * @since 2026-12-11
 */
@RestController
@RequestMapping("/platform/api/work-order")
@RequiredArgsConstructor
@Tag(name = "平台端-全局工单查询")
public class PlatformWorkOrderController {

    /** 平台端全局工单查询服务。 */
    private final PlatformWorkOrderService platformWorkOrderService;

    /**
     * 平台端全局工单分页查询。
     *
     * @param param 分页与筛选参数（支持按 tenantCode 过滤）
     * @return 全局工单分页结果
     */
    @PostMapping("/page")
    @Operation(summary = "全局工单分页", description = "跨租户监管查询，支持按租户编码、状态、优先级、关键字与时间范围筛选")
    @SaCheckPermission("platform:work-order:page")
    public CommonResponse<PageResult<PlatformWorkOrderVO>> page(@Valid @RequestBody PlatformWorkOrderPageParam param) {
        return CommonResponse.ok(platformWorkOrderService.page(param));
    }

    /**
     * 平台端全局工单详情查询。
     *
     * @param param 工单业务 ID 参数
     * @return 全局工单完整详情
     */
    @PostMapping("/detail")
    @Operation(summary = "全局工单详情", description = "跨租户查看工单完整信息、日志时间线、附件元数据与派工历史")
    @SaCheckPermission("platform:work-order:detail")
    public CommonResponse<PlatformWorkOrderDetailVO> detail(@Valid @RequestBody WorkOrderUidParam param) {
        return CommonResponse.ok(platformWorkOrderService.detail(param.getOrderUid()));
    }
}
