package com.ansu.qa;

/** 小安的问题意图：路由结果会写入 qa_log.intent，并决定应答策略。 */
public enum QaIntent {
    REGULATION_QA("regulation_qa"),
    ACCOUNT_STATUS("account_status"),
    META_CAPABILITY("meta_capability"),
    OOS("oos"),
    GENERAL("general");

    private final String code;

    QaIntent(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }
}