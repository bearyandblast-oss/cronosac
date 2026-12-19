package net.cronosac.paper;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.EnumMap;

final class PlayerState {
    int airTicks;
    int speedBuffer;
    int flightBuffer;
    final Deque<Long> movementTimes = new ArrayDeque<>();
    final Deque<Long> attackTimes = new ArrayDeque<>();
    final EnumMap<CheckType, Integer> violations = new EnumMap<>(CheckType.class);

    int addViolation(CheckType check) {
        int next = violations.getOrDefault(check, 0) + 1;
        violations.put(check, next);
        return next;
    }
}
