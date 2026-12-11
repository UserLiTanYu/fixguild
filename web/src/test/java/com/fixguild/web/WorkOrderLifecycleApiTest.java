package com.fixguild.web;

import com.fixguild.account.security.LoginAttemptGuard;
import com.fixguild.common.enums.ClientCode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * M3 工单全生命周期、技师端、平台端全局查询及权限/隔离集成测试。
 *
 * <p>覆盖完整闭环（创建→派单→接单→开始→完工→确认）、拒单重派、返工、取消、
 * 技师状态/并发工单上限守卫、技师本人数据范围隔离、跨租户隔离及平台端跨租户监管。</p>
 *
 * @author litanyu
 * @since 2026-12-11
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
class WorkOrderLifecycleApiTest {

    /** 种子数据：T0001 客户一。 */
    private static final String T1_CUSTOMER_1_UID = "00000000000000000000000000000501";

    /** 种子数据：T0002 客户一。 */
    private static final String T2_CUSTOMER_1_UID = "00000000000000000000000000000503";

    /** 种子数据：T0001 客户一设备一。 */
    private static final String T1_EQUIPMENT_1_UID = "00000000000000000000000000000601";

    /** 种子数据：T0001 技师一。 */
    private static final String T1_TECH_1_UID = "00000000000000000000000000000401";

    /** 种子数据：T0001 技师二。 */
    private static final String T1_TECH_2_UID = "00000000000000000000000000000402";

    /** 种子数据：T0002 技师一。 */
    private static final String T2_TECH_1_UID = "00000000000000000000000000000403";

    /** MockMvc 测试客户端。 */
    @Autowired
    private MockMvc mockMvc;

    /** JSON 序列化工具。 */
    @Autowired
    private ObjectMapper objectMapper;

    /** 登录失败锁定器。 */
    @Autowired
    private LoginAttemptGuard loginAttemptGuard;

    /** JDBC 工具，用于测试后清理工单表并恢复技师种子状态。 */
    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** 每次测试后清理工单数据与技师运行状态，保证用例间零干扰。 */
    @AfterEach
    void cleanUp() {
        jdbcTemplate.execute("DELETE FROM work_order_command");
        jdbcTemplate.execute("DELETE FROM work_order_dispatch");
        jdbcTemplate.execute("DELETE FROM work_order_attachment");
        jdbcTemplate.execute("DELETE FROM work_order_log");
        jdbcTemplate.execute("DELETE FROM work_order");
        jdbcTemplate.execute("DELETE FROM work_order_seq");
        jdbcTemplate.execute("UPDATE technician SET current_order_count = 0, max_order_count = 5, status = 1");

        loginAttemptGuard.clear(ClientCode.PLATFORM, "0", "admin");
        loginAttemptGuard.clear(ClientCode.TENANT, "T0001", "tenant_admin");
        loginAttemptGuard.clear(ClientCode.TENANT, "T0001", "tenant_user");
        loginAttemptGuard.clear(ClientCode.TENANT, "T0002", "tenant_admin");
        loginAttemptGuard.clear(ClientCode.TECHNICIAN, "T0001", "technician");
        loginAttemptGuard.clear(ClientCode.TECHNICIAN, "T0001", "technician2");
        loginAttemptGuard.clear(ClientCode.TECHNICIAN, "T0002", "technician");
    }

    /** 完整主链路：创建 → 派单 → 接单 → 开始 → 完工 → 确认，含工作量、时间线、幂等与终态保护。 */
    @Test
    void fullLifecycleCreateToConfirmShouldWork() throws Exception {
        String tenantToken = loginTenant("T0001", "tenant_admin");
        String tech1Token = loginTechnician("T0001", "technician");

        // 1. 创建工单
        String orderUid = createOrder(tenantToken, T1_CUSTOMER_1_UID, T1_EQUIPMENT_1_UID,
                "主链路闭环工单", "REQ-LC-CREATE");

        // 2. 派单给技师一
        JsonNode assignResp = postJson("/tenant/api/work-order/assign", tenantToken, "tenant", "REQ-LC-ASSIGN", """
                {
                  "orderUid": "%s",
                  "technicianUid": "%s",
                  "remark": "请尽快上门排查"
                }
                """.formatted(orderUid, T1_TECH_1_UID));
        assertThat(assignResp.path("code").asInt()).isZero();

        // 相同 requestId 重复派单应幂等返回 0，不产生第二条派工或日志
        JsonNode assignReplay = postJson("/tenant/api/work-order/assign", tenantToken, "tenant", "REQ-LC-ASSIGN", """
                {
                  "orderUid": "%s",
                  "technicianUid": "%s",
                  "remark": "请尽快上门排查"
                }
                """.formatted(orderUid, T1_TECH_1_UID));
        assertThat(assignReplay.path("code").asInt()).isZero();

        JsonNode afterAssign = getTenantDetail(tenantToken, orderUid);
        assertThat(afterAssign.path("status").asString()).isEqualTo("ASSIGNED");
        assertThat(afterAssign.path("version").asInt()).isEqualTo(1);
        assertThat(afterAssign.path("technicianUid").asString()).isEqualTo(T1_TECH_1_UID);
        assertThat(afterAssign.path("assignTime").asString()).isNotBlank();
        assertThat(afterAssign.path("dispatches")).hasSize(1);
        assertThat(afterAssign.path("dispatches").get(0).path("status").asInt()).isEqualTo(1);

        // 校验技师工作量与技师端今日概览
        JsonNode workload = postJson("/tenant/api/technician/workload", tenantToken, "tenant", null, """
                {"keyword": "TECH0001"}
                """);
        assertThat(workload.path("code").asInt()).isZero();
        assertThat(workload.path("data").get(0).path("currentOrderCount").asInt()).isEqualTo(1);
        assertThat(workload.path("data").get(0).path("assignedCount").asInt()).isEqualTo(1);

        JsonNode todayAssigned = postJson("/technician/api/work-order/today", tech1Token, "technician", null, null);
        assertThat(todayAssigned.path("code").asInt()).isZero();
        assertThat(todayAssigned.path("data").path("pendingAcceptCount").asInt()).isEqualTo(1);
        assertThat(todayAssigned.path("data").path("activeOrders")).hasSize(1);

        // 技师端分页与详情均可见
        JsonNode techPage = postJson("/technician/api/work-order/page", tech1Token, "technician", null, """
                {"pageNum": 1, "pageSize": 10, "status": "ASSIGNED"}
                """);
        assertThat(techPage.path("code").asInt()).isZero();
        assertThat(techPage.path("data").path("total").asLong()).isEqualTo(1L);

        JsonNode techDetail = postJson("/technician/api/work-order/detail", tech1Token, "technician", null, """
                {"orderUid": "%s"}
                """.formatted(orderUid));
        assertThat(techDetail.path("code").asInt()).isZero();
        assertThat(techDetail.path("data").path("orderUid").asString()).isEqualTo(orderUid);

        // 3. 技师接单
        JsonNode acceptResp = postJson("/technician/api/work-order/accept", tech1Token, "technician", "REQ-LC-ACCEPT", """
                {"orderUid": "%s", "remark": "已接单，准备出发"}
                """.formatted(orderUid));
        assertThat(acceptResp.path("code").asInt()).isZero();

        JsonNode afterAccept = getTenantDetail(tenantToken, orderUid);
        assertThat(afterAccept.path("status").asString()).isEqualTo("ACCEPTED");
        assertThat(afterAccept.path("version").asInt()).isEqualTo(2);
        assertThat(afterAccept.path("acceptTime").asString()).isNotBlank();
        assertThat(afterAccept.path("dispatches").get(0).path("status").asInt()).isEqualTo(2);
        assertThat(afterAccept.path("dispatches").get(0).path("acceptTime").asString()).isNotBlank();

        // 4. 技师开始处理
        JsonNode startResp = postJson("/technician/api/work-order/start", tech1Token, "technician", "REQ-LC-START", """
                {"orderUid": "%s"}
                """.formatted(orderUid));
        assertThat(startResp.path("code").asInt()).isZero();

        JsonNode afterStart = getTenantDetail(tenantToken, orderUid);
        assertThat(afterStart.path("status").asString()).isEqualTo("IN_PROGRESS");
        assertThat(afterStart.path("version").asInt()).isEqualTo(3);
        assertThat(afterStart.path("startTime").asString()).isNotBlank();

        // 5. 完工守卫校验：无完工说明 / 无附件 / 非图片附件均应返回 400
        JsonNode completeNoPhoto = postJson("/technician/api/work-order/complete",
                tech1Token, "technician", "REQ-LC-COMP-BAD1", """
                {
                  "orderUid": "%s",
                  "finishRemark": "修好了",
                  "attachments": []
                }
                """.formatted(orderUid));
        assertThat(completeNoPhoto.path("code").asInt()).isEqualTo(400);

        JsonNode completePdfOnly = postJson("/technician/api/work-order/complete",
                tech1Token, "technician", "REQ-LC-COMP-BAD2", """
                {
                  "orderUid": "%s",
                  "finishRemark": "仅传 PDF 无照片",
                  "attachments": [
                    {
                      "fileName": "report.pdf",
                      "fileKey": "workorder/2026/12/11/report.pdf",
                      "fileType": 3
                    }
                  ]
                }
                """.formatted(orderUid));
        assertThat(completePdfOnly.path("code").asInt()).isEqualTo(400);

        // 合法完工提交（含图片附件）
        JsonNode completeResp = postJson("/technician/api/work-order/complete",
                tech1Token, "technician", "REQ-LC-COMPLETE", """
                {
                  "orderUid": "%s",
                  "finishRemark": "更换启动电容并清洗滤网，试机正常",
                  "attachments": [
                    {
                      "fileName": "after.jpg",
                      "fileKey": "workorder/2026/12/11/after.jpg",
                      "fileType": 1,
                      "fileSize": 51200
                    }
                  ]
                }
                """.formatted(orderUid));
        assertThat(completeResp.path("code").asInt()).isZero();

        JsonNode afterComplete = getTenantDetail(tenantToken, orderUid);
        assertThat(afterComplete.path("status").asString()).isEqualTo("COMPLETED");
        assertThat(afterComplete.path("version").asInt()).isEqualTo(4);
        assertThat(afterComplete.path("finishTime").asString()).isNotBlank();
        assertThat(afterComplete.path("finishRemark").asString()).isEqualTo("更换启动电容并清洗滤网，试机正常");
        assertThat(afterComplete.path("attachments")).hasSize(1);
        assertThat(afterComplete.path("attachments").get(0).path("uploaderType").asInt()).isEqualTo(3);

        // 完工后技师在办工单数归零、今日完工数 +1
        assertThat(getTechnicianOrderCount(T1_TECH_1_UID)).isZero();
        JsonNode todayDone = postJson("/technician/api/work-order/today", tech1Token, "technician", null, null);
        assertThat(todayDone.path("data").path("todayCompletedCount").asInt()).isEqualTo(1);
        assertThat(todayDone.path("data").path("activeOrders")).isEmpty();

        // 6. 租户端确认完工
        JsonNode confirmResp = postJson("/tenant/api/work-order/confirm", tenantToken, "tenant", "REQ-LC-CONFIRM", """
                {"orderUid": "%s", "remark": "客户现场验收满意"}
                """.formatted(orderUid));
        assertThat(confirmResp.path("code").asInt()).isZero();

        JsonNode afterConfirm = getTenantDetail(tenantToken, orderUid);
        assertThat(afterConfirm.path("status").asString()).isEqualTo("CONFIRMED");
        assertThat(afterConfirm.path("version").asInt()).isEqualTo(5);
        assertThat(afterConfirm.path("confirmTime").asString()).isNotBlank();
        assertThat(afterConfirm.path("logs")).hasSize(6);
        for (int i = 0; i < afterConfirm.path("logs").size(); i++) {
            assertThat(afterConfirm.path("logs").get(i).path("traceId").asString()).isNotBlank();
            assertThat(afterConfirm.path("logs").get(i).path("operatorName").asString()).isNotBlank();
        }

        // 7. 终态不可取消或返工，且不产生脏日志
        JsonNode cancelTerminal = postJson("/tenant/api/work-order/cancel", tenantToken, "tenant", "REQ-LC-CANCEL-TERM", """
                {"orderUid": "%s", "cancelReason": "尝试取消终态"}
                """.formatted(orderUid));
        assertThat(cancelTerminal.path("code").asInt()).isEqualTo(400);

        JsonNode reopenTerminal = postJson("/tenant/api/work-order/reopen", tenantToken, "tenant", "REQ-LC-REOPEN-TERM", """
                {"orderUid": "%s", "reason": "尝试返工终态"}
                """.formatted(orderUid));
        assertThat(reopenTerminal.path("code").asInt()).isEqualTo(400);

        assertThat(getTenantDetail(tenantToken, orderUid).path("logs")).hasSize(6);
    }

    /** 拒单回待派单、重新派单给其他技师、返工及二次完工确认闭环。 */
    @Test
    void rejectReassignAndReopenShouldWork() throws Exception {
        String tenantToken = loginTenant("T0001", "tenant_admin");
        String tech1Token = loginTechnician("T0001", "technician");
        String tech2Token = loginTechnician("T0001", "technician2");

        String orderUid = createOrder(tenantToken, T1_CUSTOMER_1_UID, null, "拒单返工测试工单", "REQ-RR-CREATE");

        // 派单给技师一
        assertThat(postJson("/tenant/api/work-order/assign", tenantToken, "tenant", "REQ-RR-ASSIGN1", """
                {"orderUid": "%s", "technicianUid": "%s"}
                """.formatted(orderUid, T1_TECH_1_UID)).path("code").asInt()).isZero();
        assertThat(getTechnicianOrderCount(T1_TECH_1_UID)).isEqualTo(1);

        // 技师一拒单（缺原因返回 400）
        assertThat(postJson("/technician/api/work-order/reject", tech1Token, "technician", "REQ-RR-REJ-BAD", """
                {"orderUid": "%s", "reason": "   "}
                """.formatted(orderUid)).path("code").asInt()).isEqualTo(400);

        // 技师一正常拒单
        assertThat(postJson("/technician/api/work-order/reject", tech1Token, "technician", "REQ-RR-REJECT", """
                {"orderUid": "%s", "reason": "当日排期已满"}
                """.formatted(orderUid)).path("code").asInt()).isZero();

        JsonNode afterReject = getTenantDetail(tenantToken, orderUid);
        assertThat(afterReject.path("status").asString()).isEqualTo("PENDING");
        assertThat(afterReject.path("technicianUid").isNull()).isTrue();
        assertThat(afterReject.path("assignTime").isNull()).isTrue();
        assertThat(afterReject.path("dispatches")).hasSize(1);
        assertThat(afterReject.path("dispatches").get(0).path("status").asInt()).isEqualTo(3);
        assertThat(afterReject.path("dispatches").get(0).path("rejectReason").asString()).isEqualTo("当日排期已满");
        assertThat(getTechnicianOrderCount(T1_TECH_1_UID)).isZero();

        // 重新派单给技师二 -> 接单 -> 开始 -> 完工
        assertThat(postJson("/tenant/api/work-order/assign", tenantToken, "tenant", "REQ-RR-ASSIGN2", """
                {"orderUid": "%s", "technicianUid": "%s"}
                """.formatted(orderUid, T1_TECH_2_UID)).path("code").asInt()).isZero();
        assertThat(getTechnicianOrderCount(T1_TECH_2_UID)).isEqualTo(1);
        assertThat(getTenantDetail(tenantToken, orderUid).path("dispatches")).hasSize(2);

        assertThat(postJson("/technician/api/work-order/accept", tech2Token, "technician", "REQ-RR-ACCEPT2", """
                {"orderUid": "%s"}
                """.formatted(orderUid)).path("code").asInt()).isZero();
        assertThat(postJson("/technician/api/work-order/start", tech2Token, "technician", "REQ-RR-START2", """
                {"orderUid": "%s"}
                """.formatted(orderUid)).path("code").asInt()).isZero();
        assertThat(postJson("/technician/api/work-order/complete", tech2Token, "technician", "REQ-RR-COMP1", """
                {
                  "orderUid": "%s",
                  "finishRemark": "首次维修完工",
                  "attachments": [{"fileName": "c1.jpg", "fileKey": "workorder/c1.jpg", "fileType": 1}]
                }
                """.formatted(orderUid)).path("code").asInt()).isZero();
        assertThat(getTechnicianOrderCount(T1_TECH_2_UID)).isZero();

        // 租户发起返工（缺原因返回 400）
        assertThat(postJson("/tenant/api/work-order/reopen", tenantToken, "tenant", "REQ-RR-REOPEN-BAD", """
                {"orderUid": "%s", "reason": ""}
                """.formatted(orderUid)).path("code").asInt()).isEqualTo(400);

        // 正常返工：回到 IN_PROGRESS、清空 finishTime、技师二工作量恢复 +1
        assertThat(postJson("/tenant/api/work-order/reopen", tenantToken, "tenant", "REQ-RR-REOPEN", """
                {"orderUid": "%s", "reason": "复检发现仍有异响"}
                """.formatted(orderUid)).path("code").asInt()).isZero();

        JsonNode afterReopen = getTenantDetail(tenantToken, orderUid);
        assertThat(afterReopen.path("status").asString()).isEqualTo("IN_PROGRESS");
        assertThat(afterReopen.path("finishTime").isNull()).isTrue();
        assertThat(getTechnicianOrderCount(T1_TECH_2_UID)).isEqualTo(1);

        // 技师二二次完工并由租户确认
        assertThat(postJson("/technician/api/work-order/complete", tech2Token, "technician", "REQ-RR-COMP2", """
                {
                  "orderUid": "%s",
                  "finishRemark": "更换风机轴承，异响彻底消除",
                  "attachments": [{"fileName": "c2.jpg", "fileKey": "workorder/c2.jpg", "fileType": 1}]
                }
                """.formatted(orderUid)).path("code").asInt()).isZero();
        assertThat(getTechnicianOrderCount(T1_TECH_2_UID)).isZero();

        assertThat(postJson("/tenant/api/work-order/confirm", tenantToken, "tenant", "REQ-RR-CONFIRM", """
                {"orderUid": "%s"}
                """.formatted(orderUid)).path("code").asInt()).isZero();
        assertThat(getTenantDetail(tenantToken, orderUid).path("status").asString()).isEqualTo("CONFIRMED");
    }

    /** 待派单与在办态取消工单应同步取消派工并释放技师工作量。 */
    @Test
    void cancelFromPendingAndActiveStatesShouldReleaseWorkload() throws Exception {
        String tenantToken = loginTenant("T0001", "tenant_admin");
        String tech1Token = loginTechnician("T0001", "technician");

        // 1. 待派单直接取消
        String pendingUid = createOrder(tenantToken, T1_CUSTOMER_1_UID, null, "待派单取消", "REQ-CN-C1");
        assertThat(postJson("/tenant/api/work-order/cancel", tenantToken, "tenant", "REQ-CN-BAD", """
                {"orderUid": "%s", "cancelReason": ""}
                """.formatted(pendingUid)).path("code").asInt()).isEqualTo(400);
        assertThat(postJson("/tenant/api/work-order/cancel", tenantToken, "tenant", "REQ-CN-1", """
                {"orderUid": "%s", "cancelReason": "客户取消报修"}
                """.formatted(pendingUid)).path("code").asInt()).isZero();
        JsonNode canceledPending = getTenantDetail(tenantToken, pendingUid);
        assertThat(canceledPending.path("status").asString()).isEqualTo("CANCELED");
        assertThat(canceledPending.path("cancelTime").asString()).isNotBlank();
        assertThat(canceledPending.path("cancelReason").asString()).isEqualTo("客户取消报修");

        // 2. 已接单状态取消：释放技师工作量并标记派工为 CANCELED(4)
        String activeUid = createOrder(tenantToken, T1_CUSTOMER_1_UID, null, "在办取消", "REQ-CN-C2");
        assertThat(postJson("/tenant/api/work-order/assign", tenantToken, "tenant", "REQ-CN-A2", """
                {"orderUid": "%s", "technicianUid": "%s"}
                """.formatted(activeUid, T1_TECH_1_UID)).path("code").asInt()).isZero();
        assertThat(postJson("/technician/api/work-order/accept", tech1Token, "technician", "REQ-CN-ACC2", """
                {"orderUid": "%s"}
                """.formatted(activeUid)).path("code").asInt()).isZero();
        assertThat(getTechnicianOrderCount(T1_TECH_1_UID)).isEqualTo(1);

        assertThat(postJson("/tenant/api/work-order/cancel", tenantToken, "tenant", "REQ-CN-2", """
                {"orderUid": "%s", "cancelReason": "设备更换新机无需维修"}
                """.formatted(activeUid)).path("code").asInt()).isZero();

        JsonNode canceledActive = getTenantDetail(tenantToken, activeUid);
        assertThat(canceledActive.path("status").asString()).isEqualTo("CANCELED");
        assertThat(canceledActive.path("dispatches").get(0).path("status").asInt()).isEqualTo(4);
        assertThat(getTechnicianOrderCount(T1_TECH_1_UID)).isZero();

        // 已取消终态不可再派单
        assertThat(postJson("/tenant/api/work-order/assign", tenantToken, "tenant", "REQ-CN-AGAIN", """
                {"orderUid": "%s", "technicianUid": "%s"}
                """.formatted(activeUid, T1_TECH_1_UID)).path("code").asInt()).isEqualTo(400);
    }

    /** 派单守卫：技师非可接单状态返回 400，达到最大并发工单上限返回 409。 */
    @Test
    void assignGuardsOnTechnicianStatusAndMaxLoadShouldBlock() throws Exception {
        String tenantToken = loginTenant("T0001", "tenant_admin");

        String order1 = createOrder(tenantToken, T1_CUSTOMER_1_UID, null, "守卫测试1", "REQ-GD-C1");
        String order2 = createOrder(tenantToken, T1_CUSTOMER_1_UID, null, "守卫测试2", "REQ-GD-C2");

        // 1. 技师处于休息状态（status=3）禁止派单
        jdbcTemplate.update("UPDATE technician SET status = 3 WHERE uid = ?", T1_TECH_1_UID);
        JsonNode restAssign = postJson("/tenant/api/work-order/assign", tenantToken, "tenant", "REQ-GD-REST", """
                {"orderUid": "%s", "technicianUid": "%s"}
                """.formatted(order1, T1_TECH_1_UID));
        assertThat(restAssign.path("code").asInt()).isEqualTo(400);
        assertThat(getTenantDetail(tenantToken, order1).path("status").asString()).isEqualTo("PENDING");

        // 2. 恢复可接单并将最大并行工单数设为 1，第 1 单成功，第 2 单满载返回 409
        jdbcTemplate.update("UPDATE technician SET status = 1, max_order_count = 1 WHERE uid = ?", T1_TECH_1_UID);
        assertThat(postJson("/tenant/api/work-order/assign", tenantToken, "tenant", "REQ-GD-OK1", """
                {"orderUid": "%s", "technicianUid": "%s"}
                """.formatted(order1, T1_TECH_1_UID)).path("code").asInt()).isZero();
        assertThat(getTechnicianOrderCount(T1_TECH_1_UID)).isEqualTo(1);

        JsonNode overLoad = postJson("/tenant/api/work-order/assign", tenantToken, "tenant", "REQ-GD-FULL", """
                {"orderUid": "%s", "technicianUid": "%s"}
                """.formatted(order2, T1_TECH_1_UID));
        assertThat(overLoad.path("code").asInt()).isEqualTo(409);
        assertThat(getTenantDetail(tenantToken, order2).path("status").asString()).isEqualTo("PENDING");
        assertThat(getTechnicianOrderCount(T1_TECH_1_UID)).isEqualTo(1);
    }

    /** 技师本人数据范围、同租户越权（查 404 / 写 403）、跨租户隔离（404）与 RBAC 403。 */
    @Test
    void technicianDataScopeCrossTenantAndPermissionsShouldBeEnforced() throws Exception {
        String t1Admin = loginTenant("T0001", "tenant_admin");
        String t1User = loginTenant("T0001", "tenant_user");
        String t2Admin = loginTenant("T0002", "tenant_admin");
        String t1Tech2 = loginTechnician("T0001", "technician2");
        String t2Tech1 = loginTechnician("T0002", "technician");

        String t1OrderUid = createOrder(t1Admin, T1_CUSTOMER_1_UID, null, "T1 技师一专属工单", "REQ-ISO-C1");
        assertThat(postJson("/tenant/api/work-order/assign", t1Admin, "tenant", "REQ-ISO-A1", """
                {"orderUid": "%s", "technicianUid": "%s"}
                """.formatted(t1OrderUid, T1_TECH_1_UID)).path("code").asInt()).isZero();

        // 1. 同租户技师二不可见技师一工单：分页为空、今日为空、详情 404
        assertThat(postJson("/technician/api/work-order/page", t1Tech2, "technician", null, "{}")
                .path("data").path("total").asLong()).isZero();
        assertThat(postJson("/technician/api/work-order/today", t1Tech2, "technician", null, null)
                .path("data").path("activeOrders")).isEmpty();
        assertThat(postJson("/technician/api/work-order/detail", t1Tech2, "technician", null, """
                {"orderUid": "%s"}
                """.formatted(t1OrderUid)).path("code").asInt()).isEqualTo(404);

        // 2. 同租户技师二越权执行写命令均返回 403
        assertThat(postJson("/technician/api/work-order/accept", t1Tech2, "technician", "REQ-ISO-403-1", """
                {"orderUid": "%s"}
                """.formatted(t1OrderUid)).path("code").asInt()).isEqualTo(403);
        assertThat(postJson("/technician/api/work-order/reject", t1Tech2, "technician", "REQ-ISO-403-2", """
                {"orderUid": "%s", "reason": "越权拒单"}
                """.formatted(t1OrderUid)).path("code").asInt()).isEqualTo(403);
        assertThat(postJson("/technician/api/work-order/start", t1Tech2, "technician", "REQ-ISO-403-3", """
                {"orderUid": "%s"}
                """.formatted(t1OrderUid)).path("code").asInt()).isEqualTo(403);
        assertThat(postJson("/technician/api/work-order/complete", t1Tech2, "technician", "REQ-ISO-403-4", """
                {
                  "orderUid": "%s",
                  "finishRemark": "越权完工",
                  "attachments": [{"fileName": "x.jpg", "fileKey": "workorder/x.jpg", "fileType": 1}]
                }
                """.formatted(t1OrderUid)).path("code").asInt()).isEqualTo(403);

        // 3. 跨租户技师与租户管理员按 uid 查询/操作 T1 工单均返回 404
        assertThat(postJson("/technician/api/work-order/detail", t2Tech1, "technician", null, """
                {"orderUid": "%s"}
                """.formatted(t1OrderUid)).path("code").asInt()).isEqualTo(404);
        assertThat(postJson("/technician/api/work-order/accept", t2Tech1, "technician", "REQ-ISO-404-1", """
                {"orderUid": "%s"}
                """.formatted(t1OrderUid)).path("code").asInt()).isEqualTo(404);
        assertThat(postJson("/tenant/api/work-order/assign", t2Admin, "tenant", "REQ-ISO-404-2", """
                {"orderUid": "%s", "technicianUid": "%s"}
                """.formatted(t1OrderUid, T2_TECH_1_UID)).path("code").asInt()).isEqualTo(404);
        assertThat(postJson("/tenant/api/work-order/cancel", t2Admin, "tenant", "REQ-ISO-404-3", """
                {"orderUid": "%s", "cancelReason": "跨租户取消"}
                """.formatted(t1OrderUid)).path("code").asInt()).isEqualTo(404);

        // 4. 租户普通用户调用状态命令接口均返回 403
        assertThat(postJson("/tenant/api/work-order/assign", t1User, "tenant", "REQ-403-A", """
                {"orderUid": "%s", "technicianUid": "%s"}
                """.formatted(t1OrderUid, T1_TECH_1_UID)).path("code").asInt()).isEqualTo(403);
        assertThat(postJson("/tenant/api/work-order/cancel", t1User, "tenant", "REQ-403-C", """
                {"orderUid": "%s", "cancelReason": "无权限"}
                """.formatted(t1OrderUid)).path("code").asInt()).isEqualTo(403);
        assertThat(postJson("/tenant/api/work-order/confirm", t1User, "tenant", "REQ-403-CF", """
                {"orderUid": "%s"}
                """.formatted(t1OrderUid)).path("code").asInt()).isEqualTo(403);
        assertThat(postJson("/tenant/api/work-order/reopen", t1User, "tenant", "REQ-403-RO", """
                {"orderUid": "%s", "reason": "无权限"}
                """.formatted(t1OrderUid)).path("code").asInt()).isEqualTo(403);
    }

    /** 平台端全局工单查询支持跨租户分页与按租户过滤，非平台账号返回 403。 */
    @Test
    void platformGlobalWorkOrderQueryShouldSeeAllTenantsAndBlockNonPlatform() throws Exception {
        String platformToken = loginPlatform();
        String t1Admin = loginTenant("T0001", "tenant_admin");
        String t2Admin = loginTenant("T0002", "tenant_admin");
        String t1Tech = loginTechnician("T0001", "technician");

        String t1OrderUid = createOrder(t1Admin, T1_CUSTOMER_1_UID, T1_EQUIPMENT_1_UID, "T1 平台监管工单", "REQ-PF-C1");
        String t2OrderUid = createOrder(t2Admin, T2_CUSTOMER_1_UID, null, "T2 平台监管工单", "REQ-PF-C2");

        // 1. 全局分页可同时看到两个租户工单并带 tenantId
        JsonNode allPage = postJson("/platform/api/work-order/page", platformToken, "platform", null, """
                {"pageNum": 1, "pageSize": 20}
                """);
        assertThat(allPage.path("code").asInt()).isZero();
        assertThat(allPage.path("data").path("total").asLong()).isEqualTo(2L);
        assertThat(allPage.path("data").path("records").get(0).has("id")).isFalse();
        assertThat(allPage.path("data").path("records").get(0).path("tenantId").asString()).isIn("T0001", "T0002");

        // 2. 按 tenantCode 过滤仅返回指定租户
        JsonNode t2Only = postJson("/platform/api/work-order/page", platformToken, "platform", null, """
                {"pageNum": 1, "pageSize": 20, "tenantCode": "T0002"}
                """);
        assertThat(t2Only.path("code").asInt()).isZero();
        assertThat(t2Only.path("data").path("total").asLong()).isEqualTo(1L);
        assertThat(t2Only.path("data").path("records").get(0).path("orderUid").asString()).isEqualTo(t2OrderUid);
        assertThat(t2Only.path("data").path("records").get(0).path("tenantId").asString()).isEqualTo("T0002");

        // 3. 全局详情可跨租户查询任意工单完整上下文
        JsonNode detail = postJson("/platform/api/work-order/detail", platformToken, "platform", null, """
                {"orderUid": "%s"}
                """.formatted(t1OrderUid));
        assertThat(detail.path("code").asInt()).isZero();
        assertThat(detail.path("data").path("tenantId").asString()).isEqualTo("T0001");
        assertThat(detail.path("data").path("customer").path("uid").asString()).isEqualTo(T1_CUSTOMER_1_UID);
        assertThat(detail.path("data").path("logs")).hasSize(1);

        // 4. 非平台账号禁止访问平台全局查询
        assertThat(postJson("/platform/api/work-order/page", t1Admin, "tenant", null, "{}")
                .path("code").asInt()).isEqualTo(403);
        assertThat(postJson("/platform/api/work-order/detail", t1Tech, "technician", null, """
                {"orderUid": "%s"}
                """.formatted(t1OrderUid)).path("code").asInt()).isEqualTo(403);
    }

    /** 辅助：租户端创建工单并返回 orderUid。 */
    private String createOrder(String tenantToken, String customerUid, String equipmentUid,
                               String title, String requestId) throws Exception {
        String equipmentJson = equipmentUid == null ? "" : "\"equipmentUid\": \"%s\",".formatted(equipmentUid);
        JsonNode resp = postJson("/tenant/api/work-order/create", tenantToken, "tenant", requestId, """
                {
                  "customerUid": "%s",
                  %s
                  "title": "%s",
                  "priority": 3
                }
                """.formatted(customerUid, equipmentJson, title));
        assertThat(resp.path("code").asInt()).isZero();
        return resp.path("data").path("orderUid").asString();
    }

    /** 辅助：查询租户端工单详情 data 节点。 */
    private JsonNode getTenantDetail(String tenantToken, String orderUid) throws Exception {
        JsonNode resp = postJson("/tenant/api/work-order/detail", tenantToken, "tenant", null, """
                {"orderUid": "%s"}
                """.formatted(orderUid));
        assertThat(resp.path("code").asInt()).isZero();
        return resp.path("data");
    }

    /** 辅助：查询数据库中技师的在办工单数。 */
    private int getTechnicianOrderCount(String techUid) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT current_order_count FROM technician WHERE uid = ?", Integer.class, techUid);
        return count == null ? -1 : count;
    }

    /** 平台管理员登录。 */
    private String loginPlatform() throws Exception {
        return login("/account/api/platform/login", """
                {"username": "admin", "password": "admin123"}
                """);
    }

    /** 租户端登录。 */
    private String loginTenant(String tenantCode, String username) throws Exception {
        return login("/account/api/tenant/login", """
                {"tenantCode": "%s", "username": "%s", "password": "admin123"}
                """.formatted(tenantCode, username));
    }

    /** 技师端登录。 */
    private String loginTechnician(String tenantCode, String username) throws Exception {
        return login("/account/api/technician/login", """
                {"tenantCode": "%s", "username": "%s", "password": "admin123"}
                """.formatted(tenantCode, username));
    }

    private String login(String path, String body) throws Exception {
        MvcResult result = mockMvc.perform(post(path)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        assertThat(json.path("code").asInt()).isZero();
        return json.path("data").path("tokenValue").asString();
    }

    private JsonNode postJson(String path, String token, String clientCode, String requestId, String body)
            throws Exception {
        MockHttpServletRequestBuilder request = post(path)
                .header("satoken", token)
                .header("client-code", clientCode)
                .contentType(MediaType.APPLICATION_JSON);
        if (requestId != null) {
            request.header("X-Request-Id", requestId);
        }
        if (body != null) {
            request.content(body);
        }
        MvcResult result = mockMvc.perform(request)
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }
}
