package com.company.system.application.factory;

import java.util.Map;

/** 驾驶舱和问答共用本次会话可见的经营数据。 */
public interface FactoryQuery {
    Map<String, Object> board();

    /** 问答只读同时满足 factory.ask 和 factory.read 的数据。 */
    Map<String, Object> forAssistant();
}
