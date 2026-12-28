package io.github.rogeriojss.erpsync.simulator.fault;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
class FaultInterceptor implements HandlerInterceptor {

    private final FaultInjector faults;

    FaultInterceptor(FaultInjector faults) {
        this.faults = faults;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws InterruptedException {
        Thread.sleep(faults.current().delayMillis());
        if (faults.consumeFailure()) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Simulated ERP failure");
        }
        return true;
    }
}
