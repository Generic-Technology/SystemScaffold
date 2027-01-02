package com.company.system.domain.identity;

import java.util.Objects;
import java.util.UUID;

/** 身份由认证端建立。代理执行保留授权人，不能用授权人替换执行主体。 */
public record Principal(Type type, UUID id, String name, UUID authorizedBy) {
    public enum Type { HUMAN, AGENT, SYSTEM }

    public Principal {
        Objects.requireNonNull(type);
        Objects.requireNonNull(id);
        Objects.requireNonNull(name);
        if (type == Type.AGENT) Objects.requireNonNull(authorizedBy);
    }
}
