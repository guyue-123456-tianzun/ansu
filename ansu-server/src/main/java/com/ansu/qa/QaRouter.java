package com.ansu.qa;

import java.util.List;
import java.util.regex.Matcher;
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

    /** 宿管/管理员问「管理员该怎么用」「宿管端能做什么」时按能力自述处理。 */
    private static final Pattern META_ADMIN = Pattern.compile(
            "(管理员|管理端|宿管|宿管端|管理后台|后台|辅导员|维修工).{0,8}"
                    + "(怎么用|如何使用|使用说明|能做什么|能干什么|能帮我什么|能帮我做什么|有什么功能|有什么能力|怎么操作)");

    /** 对助手本人的搭话：「我能问你问题吗」「可以和你聊天吗」「你会聊天吗」。 */
    private static final Pattern META_INVITE = Pattern.compile(
            "(能|可以|能不能|可不可以|想|让我).{0,6}(问.{0,4}问题|问你|提问|咨询你|和你聊|跟你聊|陪你聊|聊聊天|聊天|说说话)"
                    + "|(你聪明吗|听得懂我说话吗|你会聊天吗|能陪我聊)");

    /** 问助手身份：「你是机器人吗」「你是真人吗」「你是什么模型」。 */
    private static final Pattern META_IDENTITY = Pattern.compile(
            "你是(真人|机器人|ai|AI|人工智能)|你是什么模型");

    /** 宿舍号：3 位数字（如 314），排除 300W/1500W 等带单位的数字。 */
    private static final Pattern ROOM_NO = Pattern.compile(
            "(?<!\\d)([1-4]\\d{2})(?!\\d)(?!\\s*(?:[Ww]|瓦|度|元|条|块|分|次|个|人|天|小时|分钟|秒|米|层|楼|年|月|日|周|岁))");
    private static final Pattern DORM_CONTEXT = Pattern.compile("(宿舍|寝室|房间|宿舍号|寝室号|房间号)");
    /** 按宿舍号查状态时允许出现的结果词（「314 宿舍」+这些词才走状态查询，避免把「314 宿舍能用热得快吗」带偏）。 */
    private static final Pattern DORM_STATE = Pattern.compile(
            "(状态|情况|怎么样|怎样|正常吗|正常不|还好吗|信息|详情|档案|记录|信用分|信用|分数|扣分|违规次数|几次"
                    + "|锁定|锁到|被锁|告警|报修|工单|申诉|断电|停电|跳闸|分闸|恢复供电|复电)");
    private static final Pattern DORM_LOOKUP = Pattern.compile("(查看|查询|查一下|查下|看看|看一下|查一查|调出|打开)");
    /** 含规定类词时优先按规定问题处理，不抢去当宿舍状态查询。 */
    private static final Pattern REG_WORDS = Pattern.compile(
            "(规定|条款|制度|办法|标准|限额|功率|瓦数|违规电器|能用|可以使用|能不能用|可以用|允许|禁止|处罚|处分|怎么算|算不算)");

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
                    + "|宿舍|寝室|用电|热得快|吹风|电饭|电炉|电磁炉|电热|限电|限流|安全|检查|查处"
                    + "|处分|罚款|规定|条例|条款|第[一二三四五六七八九十百千两0-9]+条|充电|插座|插排|排插|插线板"
                    + "|线路|负载|电阻|电费|空调|热水器|洗衣机|熄灯|门禁"
                    // 常见电器/设备短词：让学生只打一个词也能进入规定检索、常识速查与同义扩展
                    + "|电脑|笔记本|台式机|显示器|平板|手机|充电宝|充电器|电池|电动车|电瓶|平衡车|滑板车"
                    + "|暖气|取暖|电暖|暖风机|小太阳|油汀|热水壶|烧水壶|电水壶|水壶|电热杯|电热壶|热水瓶"
                    + "|火锅|煮锅|电煮锅|电饭锅|电饭煲|电压力锅|空气炸锅|炸锅|烤箱|微波炉|电饼铛|煮蛋器|蒸蛋器"
                    + "|养生壶|豆浆机|榨汁机|酸奶机|咖啡机|电熨斗|熨斗|挂烫机|烘鞋器|烘干机|干衣机|冰箱|冰柜"
                    + "|台灯|风扇|卷发棒|直发|夹板|电热毯|暖手宝|电暖宝|烤火炉|吹头发|做饭|做菜|烹饪|自炊|明火|酒精炉|卡式炉"
                    + "|吸烟|抽烟|香烟|电子烟|烟蒂|打火机|蜡烛|蚊香|电蚊香|艾灸|烧烤|煤油炉"
                    + "|饮水机|净化器|加湿器|除湿机|空气净化器|接线板|串联|私拉|乱接|电线|飞线"
                    + "|没收|暂扣|收缴|领回|热得块|热的快|电砂锅|砂锅|烤炉|面包机|三明治机|早餐机|电蒸锅|电炖锅|电热饼|热水袋|暖宝宝|蚊帐"
                    + "|宠物|养猫|养狗|养宠|小动物|仓鼠|乌龟|自行车"
                    // 口语化的违规处置问法：「被发现了会怎么处理」「被查到怎么办」「被举报了会怎么样」
                    + "|被发现|被查到|被查出|被逮|抓到|被举报");

    private static final Pattern DORM_LIFE = Pattern.compile(
            "(宿舍|寝室|室友|学校|校园|食堂|澡堂|洗澡|热水|断网|校园网|作息|生活服务)");

    /** 常见安全常识与基础电气概念：走通用对话，侧车离线时由 CommonsenseAnswers 兜底。 */
    private static final Pattern COMMON_SENSE = Pattern.compile(
            "(触电|被电|电伤人|电气火灾|电器着火|电器起火|起火|着火|火灾|灭火器|消防|119|120|110"
                    + "|地震|燃气|煤气|液化气|一氧化碳|湿手|电瓶|电池充电|飞线|功率因数|电压|电流"
                    + "|漏电保护|漏保|空气开关|断路器|插线板|充电宝|步枪|手枪|枪支|管制刀具|匕首"
                    + "|宠物|养猫|养狗|养宠|小动物|仓鼠|乌龟|充电器|手机充电|地震|燃气|液化气|煤气|一氧化碳|导线)");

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
        if (META.matcher(combined).find() || META_ADMIN.matcher(combined).find()) {
            return new Decision(QaIntent.META_CAPABILITY, query, "capability");
        }
        if (META_IDENTITY.matcher(combined).find()) {
            return new Decision(QaIntent.META_CAPABILITY, query, "identity");
        }
        // 搭话类问法（「我能问你问题吗」）只有在不含具体规定/宿舍状态内容时才走能力自述，
        // 「能问你一下热得快算违规吗」仍应进入规定检索
        if (META_INVITE.matcher(combined).find()
                && !REGULATION_HINT.matcher(combined).find()
                && !isAccountQuestion(combined)) {
            return new Decision(QaIntent.META_CAPABILITY, query, "invite");
        }
        String room = extractRoom(combined);
        if (room != null && DORM_CONTEXT.matcher(combined).find()
                && !REG_WORDS.matcher(combined).find()
                && (DORM_STATE.matcher(combined).find() || DORM_LOOKUP.matcher(combined).find())) {
            String sub = accountSubtopic(combined);
            return new Decision(QaIntent.ACCOUNT_STATUS, query, "dorm:" + room + ":" + (sub == null ? "" : sub));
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

    static String extractRoom(String text) {
        if (text == null) {
            return null;
        }
        Matcher m = ROOM_NO.matcher(text);
        return m.find() ? m.group(1) : null;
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