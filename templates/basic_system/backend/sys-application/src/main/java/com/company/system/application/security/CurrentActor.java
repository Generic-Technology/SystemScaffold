package com.company.system.application.security;

import com.company.system.application.exception.ForbiddenException;
import com.company.system.application.exception.UnauthorizedException;

public final class CurrentActor {
    private static final ThreadLocal<Actor> CURRENT = new ThreadLocal<>();

    private CurrentActor() {}

    public static Actor get() {
        Actor actor = CURRENT.get();
        if (actor == null) throw new UnauthorizedException();
        return actor;
    }

    public static Actor require(String permission) {
        Actor actor = get();
        if (!actor.has(permission)) throw new ForbiddenException();
        return actor;
    }

    public static void bind(Actor actor) { CURRENT.set(actor); }
    public static void clear() { CURRENT.remove(); }
}
