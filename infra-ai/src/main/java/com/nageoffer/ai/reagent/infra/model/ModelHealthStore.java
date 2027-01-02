package com.nageoffer.ai.reagent.infra.model;

import com.nageoffer.ai.reagent.infra.config.AIModelProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

@Component
@RequiredArgsConstructor
public class ModelHealthStore {
    private final AIModelProperties properties;
    private final Map<String, ModelHealth> healthById = new ConcurrentHashMap<>();
    private final AtomicLong probeTokenSeq = new AtomicLong();

    public record CallPermit(String modelId, long halfOpenToken) {
    }

    public boolean isUnavilable(String id) {
        ModelHealth health = healthById.get(id);
        if (health == null) {
            return false;
        }
        if (health.state == State.OPEN && health.openUntil > System.currentTimeMillis()) {
            return true;
        }
        return health.state == State.HALF_OPEN && health.halfOpenInFlight;
    }

    public CallPermit allowCall(String id) {
        if (id == null) {
            return null;
        }

        long now = System.currentTimeMillis();
        AtomicReference<CallPermit> granted = new AtomicReference<>();
        healthById.compute(id, (k, v) -> {
            if (v == null) {
                v = new ModelHealth();
            }
            if (v.state == State.OPEN) {
                if (v.openUntil > now) {
                    return v;
                }
                v.state = State.HALF_OPEN;
                v.halfOpenInFlight = true;
                v.halfOpenToken = probeTokenSeq.incrementAndGet();
                granted.set(new CallPermit(id, v.halfOpenToken));
                return v;
            }
            if (v.state == State.HALF_OPEN) {
                if (v.halfOpenInFlight) {
                    return v;
                }
                v.halfOpenInFlight = true;
                v.halfOpenToken = probeTokenSeq.incrementAndGet();
                granted.set(new CallPermit(id, v.halfOpenToken));
                return v;
            }
            granted.set(new CallPermit(id, 0L));
            return v;
        });
        return granted.get();
    }

    public void markSuccess(String id) {
        if (id == null) {
            return;
        }
        healthById.compute(id, (k, v) -> {
            if (v == null) {
                return new ModelHealth();
            }
            v.state = State.CLOSED;
            v.consecutiveFailures = 0;
            v.openUntil = 0;
            v.halfOpenInFlight = false;
            return v;
        });
    }

    public void markFailure(String id) {
        if (id == null) {
            return;
        }
        long now = System.currentTimeMillis();
        healthById.compute(id, (k, v) -> {
            if (v == null) {
                v = new ModelHealth();
            }
            if (v.state == State.HALF_OPEN) {

            }
            v.consecutiveFailures++;
            if (v.consecutiveFailures >= properties.getSelection().getFailureThreshold()) {
                v.state = State.OPEN;
                v.openUntil = now + properties.getSelection().getOpenDurationMs();
                v.consecutiveFailures = 0;
            }
            return v;
        });
    }

    public void releaseHalfOpenPermit(CallPermit permit) {
        if (permit == null || permit.halfOpenToken() <= 0L) {
            return;
        }
        healthById.computeIfPresent(permit.modelId(), (k, v) -> {
            if (v.state == State.HALF_OPEN && v.halfOpenInFlight && v.halfOpenToken == permit.halfOpenToken()) {
                v.halfOpenInFlight = false;
            }
            return v;
        });
    }

    private static class ModelHealth {
        private int consecutiveFailures;
        private long openUntil;
        private boolean halfOpenInFlight;
        private long halfOpenToken;
        private State state;


        private ModelHealth() {
            this.consecutiveFailures = 0;
            this.openUntil = 0L;
            this.halfOpenInFlight = false;
            this.halfOpenToken = 0L;
            this.state = State.CLOSED;
        }
    }

    private enum State {
        CLOSED,
        OPEN,
        HALF_OPEN
    }
}
