package com.company.system.server;

import com.company.system.apiimpl.web.AccessInterceptor;
import jakarta.servlet.http.HttpServletRequest;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.ResponseStatus;

/** 同步写接口先提交业务和成功审计，再由 MVC 输出响应。失败事件在回滚后独立记录。 */
@Aspect
@Component
public class AuditedWrite {
    private final TransactionTemplate transaction;
    private final AccessInterceptor access;
    private final HttpServletRequest request;

    public AuditedWrite(PlatformTransactionManager manager, AccessInterceptor access, HttpServletRequest request) {
        this.transaction = new TransactionTemplate(manager);
        this.access = access;
        this.request = request;
    }

    private record Outcome(Object response, int status) {}

    @Around("within(com.company.system.apiimpl..*) && @within(org.springframework.web.bind.annotation.RestController)"
            + " && (@annotation(org.springframework.web.bind.annotation.PostMapping)"
            + " || @annotation(org.springframework.web.bind.annotation.PutMapping)"
            + " || @annotation(org.springframework.web.bind.annotation.PatchMapping)"
            + " || @annotation(org.springframework.web.bind.annotation.DeleteMapping))")
    public Object execute(ProceedingJoinPoint call) {
        var method = ((MethodSignature) call.getSignature()).getMethod();
        var declared = AnnotatedElementUtils.findMergedAnnotation(method, ResponseStatus.class);
        var result = transaction.execute(tx -> {
            Object response;
            try {
                response = call.proceed();
            } catch (RuntimeException | Error error) {
                throw error;
            } catch (Throwable error) {
                throw new IllegalStateException(error);
            }
            int status = response instanceof ResponseEntity<?> entity ? entity.getStatusCode().value()
                    : declared == null ? 200 : declared.code().value();
            if (status >= 400) tx.setRollbackOnly();
            else access.record(request, status);
            return new Outcome(response, status);
        });
        if (result.status() < 400) access.committed(request);
        return result.response();
    }
}
