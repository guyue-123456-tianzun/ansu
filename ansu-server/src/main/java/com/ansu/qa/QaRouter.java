package com.ansu.qa;

import java.util.List;
import java.util.regex.Pattern;

/**
 * 小安意图路由：用确定性规则先分型，再决定是否检索、是否调模型，
 * 避免寒暄、域外问题被送进规定检索或无条款约束的自由生成。
 */
public final class QaRouter {

    private static final Pattern GREETING = Pattern.compile(
            "^(你好|您好|hi|hello|嗨|哈喽|在吗|早上好|上午好|中午好|下午好|晚上好)(呀|啊|小安)?[!！。,.，?？~～\\s]*$",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern THANKS = Pattern.compile(
            "^(谢谢|感谢|辛苦|多谢)(你|小安|啦|了)?[!！。,.，?？~～\\s]*$");
    private static final Pattern BYE = Pattern.compile(
            "^(再见|拜拜|晚安|回头见|下次见)[!！。,.，?？~～\\s]*$");
    private static final Pattern META = Pattern.compile(
            ".*(你是谁|你叫什么|你能做什么|你能帮我什么|你能帮我做什么|你会什么|你能干啥|能帮我什么"
                    + "|有什么功能|能干什么|有什么能力|怎么用你|使用说明|自我介绍|介绍一下自己).*");

    private static final Pattern ACCOUNT_TOPIC = Pattern.compile(
            "(信用分|信用|分数|扣分|违规|断电|停电|跳闸|分闸|锁|告警|报修|工单|申诉|恢复供电|复电)");
    private static final Pattern ACCOUNT_STATE = Pattern.compile(
            "(多少|还剩|剩多少|几次|有没有|是不是|是否|为什么|为啥|现在|目前|最近|进度|到哪了|到哪一步"
                    + "|修好|怎么还没|被锁|锁到|到几点|状态|记录)");
    private static final Pattern DORM_SELF = Pattern.compile(
            "(我的宿舍|我宿舍|本宿舍|我这|我现在|我目前).*(状态|怎么样|正常吗|什么情况)");
    private static final Pattern HOW_TO = Pattern.compile(
            "(怎么|如何|怎么办|能不能|可以吗|多久|什么时候恢复|规则|规定|标准)");

    /** 规定类提示词：沿用原有词表，补充学生常见设备与说法。 */
    private static final Pattern REGULATION_HINT = Pattern.compile(
            "违规|违章|电器|功率|瓦数|断电|停电|跳闸|恢复|复电|供电|信用分|扣分|加分|申诉|报修|维修"
                    + "|宿舍|寝室|用电|热得快|吹风机|电饭|电炉|电磁炉|电热|限电|限流|安全|检查|查处"
                    + "|处分|罚款|规定|条例|条款|第[一二三四五六七八九十百千两0-9]+条|充电|插座|插排"
                    + "|线路|负载|电阻|电费|空调|热水器|洗衣机|熄灯|门禁|没收|加湿器|电热毯|卷发棒"
                    + "|电煮锅|电火锅|电动车");

    private static final Pattern DORM_LIFE = Pattern.compile(
            "(宿舍|寝室|室友|学校|校园|食堂|澡堂|洗澡|热水|断网|校园网|作息|生活服务)");

    /** 常见安全常识与基础电气概念：走通用对话，侧车离线时由 CommonsenseAnswers 兜底。 */
    private static final Pattern COMMON_SENSE = Pattern.compile(
            "(触电|被电|电伤人|电气火灾|电器着火|电器起火|起火|着火|火灾|灭火器|消防|119|120|110"
                    + "|地震|燃气|煤气|液化气|一氧化碳|湿手|电瓶|电池充电|飞线|功率因数|电压|电流"
                    + "|漏电保护|漏保|空气开关|断路器|插线板|充电宝|步枪|手枪|枪支|管制刀具|匕首)");

    /** 短句以「那…」开头或以「…呢」结尾时，视为承接上一轮问题的追问。 */
    private static final Pattern FOLLOW_UP = Pattern.compile(
            "^(那|还有|如果|要是|另外|然后|再问|再说)|(呢|这个|那个|它)[?？。!！\\s]*$");

    private QaRouter() {
    }

    public record Decision(QaIntent intent, String query, String subtopic) {
    }

    public static Decision route(String question, List<QaService.HistoryTurn> history) {
        String q = question == null ? "" : question.trim();
        String prevUser = lastUserQuestion(history);
        boolean followUp = prevUser != null && isFollowUp(q);
        String combined = followUp ? prevUser + " " + q : q;
        String query = followUp ? combined : q;

        if (GREETING.matcher(q).matches()) {
            return new Decision(QaIntent.META_CAPABILITY, query, "greeting");
        }
        if (THANKS.matcher(q).matches()) {
            return new Decision(QaIntent.META_CAPABILITY, query, "thanks");
        }
        if (BYE.matcher(q).matches()) {
            return new Decision(QaIntent.META_CAPABILITY, query, "bye");
        }
        if (META.matcher(combined).find()) {
            return new Decision(QaIntent.META_CAPABILITY, query, "capability");
        }
        if (isAccountQuestion(combined)) {
            return new Decision(QaIntent.ACCOUNT_STATUS, query, accountSubtopic(combined));
        }
        if (REGULATION_HINT.matcher(combined).find()) {
            return new Decision(QaIntent.REGULATION_QA, query, null);
        }
        if (COMMON_SENSE.matcher(combined).find()) {
            return new Decision(QaIntent.GENERAL, query, null);
        }
        if (DORM_LIFE.matcher(combined).find()) {
            return new Decision(QaIntent.GENERAL, query, null);
        }
        return new Decision(QaIntent.OOS, query, null);
    }

    private static boolean isAccountQuestion(String text) {
        if (DORM_SELF.matcher(text).find()) {
            return true;
        }
        if (!ACCOUNT_TOPIC.matcher(text).find()) {
            return false;
        }
        if (ACCOUNT_STATE.matcher(text).find()) {
            return true;
        }
        // 「我的信用分」这类短句且没有问「怎么/如何」时，按状态查询处理；
        // 长句（例如「你好，我想问一下热得快算违规吗」）仍走规定问答
        boolean personal = text.contains("我") || text.contains("本宿舍");
        return personal && !HOW_TO.matcher(text).find() && text.length() <= 12;
    }

    private static String accountSubtopic(String text) {
        if (text.contains("申诉")) {
            return "appeal";
        }
        if (text.contains("报修") || text.contains("工单") || text.contains("修好") || text.contains("维修")) {
            return "repair";
        }
        if (text.contains("信用分") || text.contains("信用") || text.contains("分数")
                || text.contains("扣分") || text.contains("违规次数") || text.contains("几次")) {
            return "score";
        }
        if (text.contains("锁")) {
            return "lock";
        }
        if (text.contains("告警") || text.contains("断电") || text.contains("停电") || text.contains("跳闸")
                || text.contains("分闸") || text.contains("为什么") || text.contains("违规")) {
            return "alert";
        }
        return null;
    }

    static boolean isFollowUp(String question) {
        String q = question == null ? "" : question.trim();
        if (q.isEmpty() || q.length() > 16) {
            return false;
        }
        return FOLLOW_UP.matcher(q).find();
    }

    /** 取最近一轮用户提问，供追问改写使用；过长的问题不做拼接。 */
    public static String lastUserQuestion(List<QaService.HistoryTurn> history) {
        if (history == null) {
            return null;
        }
        for (int i = history.size() - 1; i >= 0; i--) {
            QaService.HistoryTurn turn = history.get(i);
            if (turn != null && "user".equals(turn.role()) && turn.content() != null
                    && !turn.content().isBlank()) {
                String text = turn.content().trim();
                return text.length() > 120 ? null : text;
            }
        }
        return null;
    }
}