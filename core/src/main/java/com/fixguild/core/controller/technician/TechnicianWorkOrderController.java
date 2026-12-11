package com.fixguild.core.controller.technician;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.fixguild.common.auth.AuthConstants;
import com.fixguild.common.domain.CommonResponse;
import com.fixguild.common.domain.PageResult;
import com.fixguild.core.param.TechnicianWorkOrderActionParam;
import com.fixguild.core.param.TechnicianWorkOrderCompleteParam;
import com.fixguild.core.param.TechnicianWorkOrderPageParam;
import com.fixguild.core.param.TechnicianWorkOrderRejectParam;
import com.fixguild.core.param.WorkOrderUidParam;
import com.fixguild.core.service.technician.TechnicianWorkOrderService;
import com.fixguild.core.vo.TechnicianTodayVO;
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
 * 技师端工单作业接口。
 *
 * <p>所有接口仅操作当前登录技师本人的工单，写命令需携带 {@code X-Request-Id} 保证请求幂等。</p>
 *
 * @author litanyu
 * @since 2026-12-11
 */
@RestController
@RequestMapping("/technician/api/work-order")
@RequiredArgsConstructor
@Tag(name = "技师端-工单作业")
public class TechnicianWorkOrderController {

    /** 技师端工单服务。 */
    private final TechnicianWorkOrderService technicianWorkOrderService;

    /**
     * 我的工单分页查询。
     *
     * @param param 分页与筛选参数
     * @return 当前技师工单分页结果
     */
    @PostMapping("/page")
    @Operation(summary = "我的工单分页")
    @SaCheckPermission("technician:work-order:page")
    public CommonResponse<PageResult<WorkOrderVO>> page(@Valid @RequestBody TechnicianWorkOrderPageParam param) {
        return CommonResponse.ok(technicianWorkOrderService.page(param));
    }

    /**
     * 我的工单详情查询。
     *
     * @param param 工单业务 ID 参数
     * @return 工单完整详情
     */
    @PostMapping("/detail")
    @Operation(summary = "我的工单详情", description = "仅可查看指派给当前技师的工单")
    @SaCheckPermission("technician:work-order:detail")
    public CommonResponse<WorkOrderDetailVO> detail(@Valid @RequestBody WorkOrderUidParam param) {
        return CommonResponse.ok(technicianWorkOrderService.detail(param.getOrderUid()));
    }

    /**
     * 今日工单概览。
     *
     * @return 在办计数、今日完工数与在办工单清单
     */
    @PostMapping("/today")
    @Operation(summary = "今日概览")
    @SaCheckPermission("technician:work-order:today")
    public CommonResponse<TechnicianTodayVO> today() {
        return CommonResponse.ok(technicianWorkOrderService.today());
    }

    /**
     * 技师接单（ASSIGNED -> ACCEPTED）。
     *
     * @param param     接单参数
     * @param requestId 请求幂等 ID
     * @return 统一响应
     */
    @PostMapping("/accept")
    @Operation(summary = "接单", description = "仅已派单且归属当前技师的工单可接单，支持高并发乐观锁与请求幂等")
    @SaCheckPermission("technician:work-order:accept")
    public CommonResponse<Void> accept(
            @Valid @RequestBody TechnicianWorkOrderActionParam param,
            @Parameter(description = "请求幂等 ID，重试时复用同一个值")
            @RequestHeader(value = AuthConstants.HEADER_REQUEST_ID, required = false) String requestId) {
        technicianWorkOrderService.accept(param, requestId);
        return CommonResponse.ok();
    }

    /**
     * 技师拒单（ASSIGNED -> PENDING）。
     *
     * @param param     拒单参数
     * @param requestId 请求幂等 ID
     * @return 统一响应
     */
    @PostMapping("/reject")
    @Operation(summary = "拒单", description = "仅已派单且归属当前技师的工单可拒单，必须填写拒单原因")
    @SaCheckPermission("technician:work-order:reject")
    public CommonResponse<Void> reject(
            @Valid @RequestBody TechnicianWorkOrderRejectParam param,
            @Parameter(description = "请求幂等 ID，重试时复用同一个值")
            @RequestHeader(value = AuthConstants.HEADER_REQUEST_ID, required = false) String requestId) {
        technicianWorkOrderService.reject(param, requestId);
        return CommonResponse.ok();
    }

    /**
     * 技师开始处理（ACCEPTED -> IN_PROGRESS）。
     *
     * @param param     开始处理参数
     * @param requestId 请求幂等 ID
     * @return 统一响应
     */
    @PostMapping("/start")
    @Operation(summary = "开始处理", description = "仅已接单且归属当前技师的工单可开始处理")
    @SaCheckPermission("technician:work-order:start")
    public CommonResponse<Void> start(
            @Valid @RequestBody TechnicianWorkOrderActionParam param,
            @Parameter(description = "请求幂等 ID，重试时复用同一个值")
            @RequestHeader(value = AuthConstants.HEADER_REQUEST_ID, required = false) String requestId) {
        technicianWorkOrderService.start(param, requestId);
        return CommonResponse.ok();
    }

    /**
     * 技师完工（IN_PROGRESS -> COMPLETED）。
     *
     * @param param     完工参数
     * @param requestId 请求幂等 ID
     * @return 统一响应
     */
    @PostMapping("/complete")
    @Operation(summary = "提交完工", description = "仅处理中且归属当前技师的工单可完工，必须填写完工说明并至少提交 1 张图片照片")
    @SaCheckPermission("technician:work-order:complete")
    public CommonResponse<Void> complete(
            @Valid @RequestBody TechnicianWorkOrderCompleteParam param,
            @Parameter(description = "请求幂等 ID，重试时复用同一个值")
            @RequestHeader(value = AuthConstants.HEADER_REQUEST_ID, required = false) String requestId) {
        technicianWorkOrderService.complete(param, requestId);
        return CommonResponse.ok();
    }
}
