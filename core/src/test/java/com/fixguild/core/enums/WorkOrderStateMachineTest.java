package com.fixguild.core.enums;

import com.fixguild.common.enums.ErrorCode;
import com.fixguild.common.exception.BusinessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.fixguild.core.enums.WorkOrderAction.ACCEPT;
import static com.fixguild.core.enums.WorkOrderAction.ASSIGN;
import static com.fixguild.core.enums.WorkOrderAction.CANCEL;
import static com.fixguild.core.enums.WorkOrderAction.COMPLETE;
import static com.fixguild.core.enums.WorkOrderAction.CONFIRM;
import static com.fixguild.core.enums.WorkOrderAction.CREATE;
import static com.fixguild.core.enums.WorkOrderAction.REJECT;
import static com.fixguild.core.enums.WorkOrderAction.REOPEN;
import static com.fixguild.core.enums.WorkOrderAction.START;
import static com.fixguild.core.enums.WorkOrderStatus.ACCEPTED;
import static com.fixguild.core.enums.WorkOrderStatus.ASSIGNED;
import static com.fixguild.core.enums.WorkOrderStatus.CANCELED;
import static com.fixguild.core.enums.WorkOrderStatus.COMPLETED;
import static com.fixguild.core.enums.WorkOrderStatus.CONFIRMED;
import static com.fixguild.core.enums.WorkOrderStatus.IN_PROGRESS;
import static com.fixguild.core.enums.WorkOrderStatus.PENDING;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 工单状态机单元测试。
 *
 * <p>覆盖全部合法流转、全部非法组合、终态限制，以及状态查询与动作表的一致性。
 * 测试不启动 Spring 上下文。</p>
 *
 * @author litanyu
 * @since 2026-11-30
 */
class WorkOrderStateMachineTest {

    /** 独立维护的期望流转表，用于校验动作表没有被误改。 */
    private static final Map<WorkOrderStatus, Set<WorkOrderStatus>> EXPECTED_TRANSITIONS = Map.of(
            PENDING, Set.of(ASSIGNED, CANCELED),
            ASSIGNED, Set.of(ACCEPTED, PENDING, CANCELED),
            ACCEPTED, Set.of(IN_PROGRESS, CANCELED),
            IN_PROGRESS, Set.of(COMPLETED, CANCELED),
            COMPLETED, Set.of(CONFIRMED, IN_PROGRESS),
            CONFIRMED, Set.of(),
            CANCELED, Set.of());

    /** 全部合法流转，CREATE 的来源状态为 null。 */
    private static final List<ExpectedTransition> LEGAL_TRANSITIONS = List.of(
            new ExpectedTransition(null, CREATE, PENDING),
            new ExpectedTransition(PENDING, ASSIGN, ASSIGNED),
            new ExpectedTransition(PENDING, CANCEL, CANCELED),
            new ExpectedTransition(ASSIGNED, ACCEPT, ACCEPTED),
            new ExpectedTransition(ASSIGNED, REJECT, PENDING),
            new ExpectedTransition(ASSIGNED, CANCEL, CANCELED),
            new ExpectedTransition(ACCEPTED, START, IN_PROGRESS),
            new ExpectedTransition(ACCEPTED, CANCEL, CANCELED),
            new ExpectedTransition(IN_PROGRESS, COMPLETE, COMPLETED),
            new ExpectedTransition(IN_PROGRESS, CANCEL, CANCELED),
            new ExpectedTransition(COMPLETED, CONFIRM, CONFIRMED),
            new ExpectedTransition(COMPLETED, REOPEN, IN_PROGRESS));

    /** 合法流转的来源状态与动作组合，用于生成非法矩阵。 */
    private static final Set<TransitionKey> LEGAL_KEYS = LEGAL_TRANSITIONS.stream()
            .map(transition -> new TransitionKey(transition.fromStatus(), transition.action()))
            .collect(Collectors.toSet());

    /**
     * 合法流转应返回期望目标状态。
     *
     * @param from     来源状态
     * @param action   动作
     * @param expected 期望目标状态
     */
    @ParameterizedTest(name = "{0} + {1} -> {2}")
    @MethodSource("legalTransitions")
    void legalTransitionShouldResolveTargetStatus(WorkOrderStatus from,
                                                  WorkOrderAction action,
                                                  WorkOrderStatus expected) {
        assertThat(action.canApplyTo(from)).isTrue();
        assertThat(action.resolveTarget(from)).isEqualTo(expected);
        if (from == null) {
            return;
        }
        assertThat(from.canTransitionTo(expected)).isTrue();
        assertThat(from.transition(action)).isEqualTo(expected);
    }

    /**
     * 非法组合必须抛出状态流转异常。
     *
     * @param from   来源状态
     * @param action 动作
     */
    @ParameterizedTest(name = "{0} + {1} 应失败")
    @MethodSource("illegalTransitions")
    void illegalTransitionShouldThrow(WorkOrderStatus from, WorkOrderAction action) {
        assertThat(action.canApplyTo(from)).isFalse();
        assertThatThrownBy(() -> action.resolveTarget(from))
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo(ErrorCode.INVALID_STATUS_TRANSITION.getCode()));
    }

    /** 终态不允许执行任何动作。 */
    @Test
    void terminalStatusShouldRejectEveryAction() {
        for (WorkOrderStatus terminal : List.of(CONFIRMED, CANCELED)) {
            assertThat(terminal.isTerminal()).isTrue();
            for (WorkOrderAction action : WorkOrderAction.values()) {
                assertThat(action.canApplyTo(terminal)).isFalse();
                assertThatThrownBy(() -> action.resolveTarget(terminal))
                        .isInstanceOfSatisfying(BusinessException.class,
                                exception -> assertThat(exception.getCode())
                                        .isEqualTo(ErrorCode.INVALID_STATUS_TRANSITION.getCode()));
            }
        }
    }

    /** 非终态判断应正确。 */
    @Test
    void nonTerminalStatusShouldNotBeTerminal() {
        assertThat(PENDING.isTerminal()).isFalse();
        assertThat(ASSIGNED.isTerminal()).isFalse();
        assertThat(ACCEPTED.isTerminal()).isFalse();
        assertThat(IN_PROGRESS.isTerminal()).isFalse();
        assertThat(COMPLETED.isTerminal()).isFalse();
    }

    /** 状态流转查询必须与期望流转表一致。 */
    @Test
    void canTransitionToShouldMatchExpectedTable() {
        for (WorkOrderStatus from : WorkOrderStatus.values()) {
            for (WorkOrderStatus target : WorkOrderStatus.values()) {
                assertThat(from.canTransitionTo(target))
                        .as("%s -> %s", from, target)
                        .isEqualTo(EXPECTED_TRANSITIONS.get(from).contains(target));
            }
        }
    }

    /** CREATE 只能从初始状态执行，已有状态时全部失败。 */
    @Test
    void createShouldOnlyBeAllowedWithoutCurrentStatus() {
        assertThat(CREATE.resolveTarget(null)).isEqualTo(PENDING);
        for (WorkOrderStatus status : WorkOrderStatus.values()) {
            assertThat(CREATE.canApplyTo(status)).isFalse();
            assertThatThrownBy(() -> CREATE.resolveTarget(status))
                    .isInstanceOf(BusinessException.class);
        }
    }

    /** 明显的动作与状态错配应失败。 */
    @Test
    void actionShouldNotApplyToWrongStatus() {
        assertThat(ACCEPT.canApplyTo(PENDING)).isFalse();
        assertThat(ASSIGN.canApplyTo(ASSIGNED)).isFalse();
        assertThat(CANCEL.canApplyTo(COMPLETED)).isFalse();
        assertThat(REOPEN.canApplyTo(IN_PROGRESS)).isFalse();
    }

    /**
     * 合法流转参数源。
     *
     * @return 合法流转参数
     */
    static Stream<Arguments> legalTransitions() {
        return LEGAL_TRANSITIONS.stream()
                .map(transition -> Arguments.of(
                        transition.fromStatus(), transition.action(), transition.targetStatus()));
    }

    /**
     * 非法流转参数源：除合法组合外的全部状态与动作组合。
     *
     * @return 非法流转参数
     */
    static Stream<Arguments> illegalTransitions() {
        List<Arguments> cases = new ArrayList<>();
        for (WorkOrderAction action : WorkOrderAction.values()) {
            if (action != CREATE) {
                cases.add(Arguments.of(null, action));
            }
        }
        for (WorkOrderStatus from : WorkOrderStatus.values()) {
            for (WorkOrderAction action : WorkOrderAction.values()) {
                if (!LEGAL_KEYS.contains(new TransitionKey(from, action))) {
                    cases.add(Arguments.of(from, action));
                }
            }
        }
        return cases.stream();
    }

    /**
     * 期望流转。
     *
     * @param fromStatus   来源状态，null 表示未创建
     * @param action       动作
     * @param targetStatus 目标状态
     */
    private record ExpectedTransition(WorkOrderStatus fromStatus,
                                      WorkOrderAction action,
                                      WorkOrderStatus targetStatus) {
    }

    /**
     * 来源状态与动作组合键。
     *
     * @param fromStatus 来源状态，null 表示未创建
     * @param action     动作
     */
    private record TransitionKey(WorkOrderStatus fromStatus, WorkOrderAction action) {
    }
}
