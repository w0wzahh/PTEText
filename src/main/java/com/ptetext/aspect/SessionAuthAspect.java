package com.ptetext.aspect;

import com.ptetext.dto.Dtos.ErrorResponse;
import com.ptetext.security.SqlScreener;
import com.ptetext.service.AuditLogger;
import com.ptetext.service.AuthService;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.util.Optional;

@Aspect
@Component
public class SessionAuthAspect {

    private final AuthService auth;
    private final AuditLogger audit;

    public SessionAuthAspect(AuthService auth, AuditLogger audit) {
        this.auth = auth;
        this.audit = audit;
    }

    @Around("@annotation(com.ptetext.aspect.RequiresSession)")
    public Object gateAccess(ProceedingJoinPoint joinPoint) throws Throwable {
        String suspicious = findSuspiciousInput(joinPoint.getArgs());
        if (suspicious != null) {
            audit.log(null, "SQLI_ATTEMPT",
                    suspicious.length() > 200 ? suspicious.substring(0, 200) : suspicious);
            return ResponseEntity.badRequest()
                    .body(new ErrorResponse(SqlScreener.pickClapback()));
        }
        String sessionId = findSessionId(joinPoint);
        Optional<Integer> userId = sessionId == null
                ? Optional.empty()
                : auth.validateSession(sessionId);
        if (userId.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new ErrorResponse("Session invalid or expired"));
        }
        SessionContext.setUserId(userId.get());
        try {
            return joinPoint.proceed();
        } finally {
            SessionContext.clear();
        }
    }

    private String findSuspiciousInput(Object[] args) {
        for (Object arg : args) {
            if (arg instanceof String s && SqlScreener.isSuspicious(s)) {
                return s;
            }
            if (arg != null && arg.getClass().isRecord()) {
                for (java.lang.reflect.RecordComponent c : arg.getClass().getRecordComponents()) {
                    try {
                        if (c.getAccessor().invoke(arg) instanceof String v
                                && SqlScreener.isSuspicious(v)) {
                            return v;
                        }
                    } catch (ReflectiveOperationException ignored) {
                    }
                }
            }
        }
        return null;
    }

    private String findSessionId(ProceedingJoinPoint joinPoint) {
        Object[] args = joinPoint.getArgs();
        String[] names = ((MethodSignature) joinPoint.getSignature()).getParameterNames();
        for (int i = 0; i < args.length; i++) {
            Object arg = args[i];
            if (arg instanceof String s && "sessionId".equals(names[i])) {
                return s;
            }
            if (arg != null) {
                try {
                    Method accessor = arg.getClass().getMethod("sessionId");
                    if (accessor.invoke(arg) instanceof String s) {
                        return s;
                    }
                } catch (NoSuchMethodException ignored) {
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(
                            "Could not read sessionId from " + arg.getClass().getSimpleName(), e);
                }
            }
        }
        return null;
    }
}
