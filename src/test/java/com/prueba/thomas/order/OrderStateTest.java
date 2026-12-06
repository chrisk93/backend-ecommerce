package com.prueba.thomas.order;

import static com.prueba.thomas.order.OrderState.CANCELLED;
import static com.prueba.thomas.order.OrderState.PAID;
import static com.prueba.thomas.order.OrderState.PENDING;
import static com.prueba.thomas.order.OrderState.SHIPPED;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

class OrderStateTest {

    private static final Set<String> ALLOWED = Set.of(
            "PENDING->PAID",
            "PENDING->CANCELLED",
            "PAID->SHIPPED",
            "PAID->CANCELLED");

    static Stream<Arguments> allCombinations() {
        return Arrays.stream(OrderState.values())
                .flatMap(from -> Arrays.stream(OrderState.values())
                        .map(to -> Arguments.of(from, to, ALLOWED.contains(from + "->" + to))));
    }

    @ParameterizedTest(name = "{0} -> {1}: {2}")
    @MethodSource("allCombinations")
    void allowsOnlyTheDefinedTransitions(OrderState from, OrderState to, boolean expected) {
        assertThat(from.canTransitionTo(to)).isEqualTo(expected);
    }

    @Test
    void coversEveryCombinationOfTheFourStates() {
        assertThat(OrderState.values()).containsExactly(PENDING, PAID, SHIPPED, CANCELLED);
        assertThat(allCombinations()).hasSize(16);
    }

    @ParameterizedTest
    @EnumSource(OrderState.class)
    void noStateTransitionsToItself(OrderState state) {
        assertThat(state.canTransitionTo(state)).isFalse();
    }

    @ParameterizedTest
    @EnumSource(value = OrderState.class, names = {"SHIPPED", "CANCELLED"})
    void finalStatesAllowNoTransition(OrderState state) {
        assertThat(OrderState.values()).noneMatch(state::canTransitionTo);
    }

    @ParameterizedTest
    @EnumSource(OrderState.class)
    void nullTargetIsNotAllowed(OrderState state) {
        assertThat(state.canTransitionTo(null)).isFalse();
    }
}
