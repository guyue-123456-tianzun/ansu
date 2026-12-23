package com.ansu.qa;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.ansu.common.TimeUtil;

/**
 * 小安的确定性话术：能力自述、域外拒答、检索未命中的归因、本宿舍状态。
 * 这些回答不走模型，保证口径一致、耗时稳定。
 */
public final class QaReplies {

    private static final DateTimeFormatter MINUTE = DateTimeFormatter.ofPattern("MM-dd HH:mm");

    private QaReplies() {
    }

    public record Reply(String text, List<Map<String, String>> links) {
        public static Reply of(String text) {
            return new Reply(text, List.of());
        }
    }

    // ---------- 能力自述 / 寒暄 ----------

    public static Reply meta(String subtopic) {
        return meta(subtopic, null);
    }

    public static Reply meta(String subtopic, String role) {
        boolean staff = QaCatalog.isStaffRole(role);
        return switch (subtopic == null ? "" : subtopic) {
            case "thanks" -> Reply.of("不客气，有需要随时问我。");
            case "bye" -> Reply.of("好的，注意用电安全。");
            case "greeting" -> Reply.of((staff
                    ? "你好，我是安宿的宿舍助手小安（宿管/管理员视图）。下面几件事可以问我：\n"
                    : "你好，我是安宿的宿舍助手小安。下面几件事都可以问我：\n")
                    + QaCatalog.capabilityLines(role)
                    + (staff
                    ? "\n比如「查看 314 宿舍状态」或「热得快算违规电器吗？」。"
                    : "\n直接说你的问题就行，比如「热得快算违规吗？」。"));
            case "identity" -> Reply.of((staff
                    ? "我是小安，安宿的宿舍助手（AI，宿管/管理员视图）。下面这些事可以问我：\n"
                    : "我是小安，安宿的宿舍助手，是一个 AI 助手。下面这些事可以问我：\n")
                    + QaCatalog.capabilityLines(role)
                    + (staff
                    ? "\n例如「查看 314 宿舍状态」。"
                    : "\n例如「热得快算违规电器吗？」。"));
            case "invite" -> Reply.of((staff
                    ? "当然可以，直接把要查的宿舍或问题告诉我就行。下面这些事可以问我：\n"
                    : "当然可以，直接说你的问题，或者想聊的也行。下面这些事可以问我：\n")
                    + QaCatalog.capabilityLines(role)
                    + (staff
                    ? "\n例如「查看 314 宿舍状态」。"
                    : "\n例如「热得快算违规电器吗？」「电器着火先做什么？」。"));
            default -> Reply.of((staff
                    ? "我是安宿的宿舍助手小安（宿管/管理员视图），可以帮你处理这几件事：\n"
                    : "我是安宿的宿舍助手小安，可以帮你处理这几件事：\n")
                    + QaCatalog.capabilityLines(role)
                    + (staff
                    ? "\n也可以直接查任意宿舍的状态，例如「查看 314 宿舍状态」。"
                    : "\n也可以直接问本宿舍的状态，例如「我的信用分还剩多少？」。"));
        };
    }

    // ---------- 域外拒答 ----------

    public static Reply outOfScope(String question) {
        return outOfScope(question, null);
    }

    public static Reply outOfScope(String question, String role) {
        String quoted = quote(question, 24);
        boolean staff = QaCatalog.isStaffRole(role);
        return Reply.of("「" + quoted + "」不在小安的服务范围里，暂时帮不上忙。\n"
                + "我可以帮你处理这些事：\n"
                + QaCatalog.capabilityLines(role)
                + "\n如果是规定问题，可以换个说法再问，例如带上设备名「热得快算违规吗？」。"
                + (staff ? "\n查宿舍状态可以直接说「查看 314 宿舍状态」。" : ""));
    }

    // ---------- 规定检索未命中：归因 + 下一步 ----------

    public static Reply noHit(String question) {
        String quoted = quote(question, 24);
        return Reply.of("暂时没有查到与「" + quoted + "」直接相关的规定依据。\n"
                + "可能是这几种情况：\n"
                + "1. 说法和规定原文不一样，例如「跳闸」在原文里写作「分闸」\n"
                + "2. 上传的规定还没有覆盖这类情况\n"
                + "3. 属于账号或流程问题，可以直接问「我的信用分还剩多少」「怎么申诉」\n"
                + "可以换个说法再问一次，或联系宿管确认；管理员也可以在规定库补充相关条款。");
    }

    /** 通用对话在模型不可用时的本机兜底。 */
    public static String chatFallback() {
        return "这个问题我暂时没有找到确切的答案。你可以换个说法再问一次，或者直接联系宿管确认。";
    }

    // ---------- 本宿舍状态 ----------

    @SuppressWarnings("unchecked")
    public static Reply account(String subtopic, Map<String, Object> snap, String role) {
        if (snap == null) {
            return accountNoDorm(role);
        }
        String room = DormStatusService.roomLabel(snap);
        return switch (subtopic == null ? "" : subtopic) {
            case "score" -> scoreReply(snap, room);
            case "lock" -> lockReply(snap, room);
            case "alert" -> alertReply(snap, room);
            case "repair" -> repairReply(snap, room);
            case "appeal" -> appealReply(snap, room);
            default -> summaryReply(snap, room);
        };
    }

    private static Reply accountNoDorm(String role) {
        List<Map<String, String>> links = new ArrayList<>();
        String text;
        switch (role == null ? "" : role) {
            case "manager", "admin" -> {
                text = "当前登录的是宿管/管理员账号，没有关联宿舍，查不到「本宿舍」的信用分和告警。"
                        + "可以直接告诉我宿舍号，例如「查看 314 宿舍状态」，或打开安全大屏查看各宿舍状态。";
                links.add(link("打开安全大屏", "/admin/dashboard"));
            }
            case "repair" -> {
                text = "当前登录的是维修工账号，没有关联宿舍。可以打开维修工作台查看工单。";
                links.add(link("打开维修工作台", "/repair/workbench"));
            }
            case "counselor" -> {
                text = "当前登录的是辅导员账号，没有关联宿舍。可以打开辅导员概览查看整体情况。";
                links.add(link("打开辅导员概览", "/counselor/overview"));
            }
            default -> text = "当前账号没有关联宿舍，查不到本宿舍的信用分、告警或报修状态。";
        }
        return new Reply(text, links);
    }

    private static Reply scoreReply(Map<String, Object> snap, String room) {
        Object lock = snap.get("lock_until");
        String lockNote = lock == null ? "" : "，当前锁定至 " + fmt(lock);
        return Reply.of("本宿舍（" + room + "）当前信用分 " + intVal(snap.get("credit_score")) + " 分，累计违规 "
                + intVal(snap.get("violation_count")) + " 次" + lockNote + "。"
                + "\n信用分怎么加、怎么恢复，可以接着问我「信用分怎么恢复」。");
    }

    private static Reply lockReply(Map<String, Object> snap, String room) {
        Object lock = snap.get("lock_until");
        if (lock != null) {
            return Reply.of("本宿舍（" + room + "）当前处于锁定状态，锁定至 " + fmt(lock) + "。\n"
                    + "锁定期间系统不会新建告警、也不会继续扣分，到期后自动解锁；管理员也可以带理由手动解锁。");
        }
        return Reply.of("本宿舍（" + room + "）当前没有被锁定，信用分 "
                + intVal(snap.get("credit_score")) + " 分，累计违规 "
                + intVal(snap.get("violation_count")) + " 次。");
    }

    @SuppressWarnings("unchecked")
    private static Reply alertReply(Map<String, Object> snap, String room) {
        Map<String, Object> alert = (Map<String, Object>) snap.get("latest_alert");
        List<Map<String, String>> links = new ArrayList<>();
        if (alert != null) {
            long id = longVal(alert.get("id"));
            StringBuilder sb = new StringBuilder();
            sb.append("本宿舍（").append(room).append("）最近一条告警：").append(fmt(alert.get("ts"))).append("，")
                    .append(alertTypeText(str(alert.get("alert_type")))).append("（")
                    .append(levelText(str(alert.get("level")))).append("），当前状态「")
                    .append(alertStatusText(str(alert.get("status")))).append("」。");
            Object trigger = alert.get("trigger_value");
            Object threshold = alert.get("threshold");
            if (trigger != null && threshold != null) {
                sb.append("触发值 ").append(number(trigger)).append(" W，判定阈值 ")
                        .append(number(threshold)).append(" W。");
            }
            sb.append("\n").append("当前信用分 ").append(intVal(snap.get("credit_score"))).append(" 分，累计违规 ")
                    .append(intVal(snap.get("violation_count"))).append(" 次。")
                    .append("\n完整功率证据、事件签名与时间线可以点下方按钮查看。");
            links.add(link("查看告警详情", "/m/alerts/" + id));
            links.add(link("打开我的报修", "/m/repairs"));
            return new Reply(sb.toString(), links);
        }
        String text = "本宿舍（" + room + "）最近没有告警记录，当前状态："
                + dormStatusText(str(snap.get("status"))) + "，信用分 "
                + intVal(snap.get("credit_score")) + " 分。\n"
                + "系统只在检测到新增阻性负荷或总功率超限时才会生成告警；如果对已有告警有异议，可以问我「怎么申诉」。";
        links.add(link("回到宿舍首页", "/m/home"));
        return new Reply(text, links);
    }

    @SuppressWarnings("unchecked")
    private static Reply repairReply(Map<String, Object> snap, String room) {
        List<Map<String, Object>> repairs = (List<Map<String, Object>>) snap.get("recent_repairs");
        List<Map<String, String>> links = new ArrayList<>();
        links.add(link("打开我的报修", "/m/repairs"));
        if (repairs == null || repairs.isEmpty()) {
            return new Reply("本宿舍（" + room + "）当前没有报修工单。\n"
                    + "插座、线路或频繁跳闸可以在「我的报修」提交，提交后可以随时问我「我的报修进度」。", links);
        }
        StringBuilder sb = new StringBuilder("本宿舍（" + room + "）最近的报修工单：");
        int shown = 0;
        for (Map<String, Object> ticket : repairs) {
            if (shown++ >= 3) {
                break;
            }
            sb.append("\n· 工单 #").append(longVal(ticket.get("id"))).append("（")
                    .append(repairCatText(str(ticket.get("category")))).append("）")
                    .append(fmt(ticket.get("created_at"))).append(" 提交，当前「")
                    .append(repairStatusText(str(ticket.get("status")))).append("」");
        }
        int open = intVal(snap.get("open_repairs"));
        if (open > 0) {
            sb.append("\n进行中的工单 ").append(open).append(" 条，点击下方按钮查看处理进度。");
        }
        return new Reply(sb.toString(), links);
    }

    @SuppressWarnings("unchecked")
    private static Reply appealReply(Map<String, Object> snap, String room) {
        Map<String, Object> appeal = (Map<String, Object>) snap.get("latest_appeal");
        if (appeal != null) {
            long alertId = longVal(appeal.get("alert_id"));
            List<Map<String, String>> links = new ArrayList<>();
            links.add(link("查看对应告警", "/m/alerts/" + alertId));
            links.add(link("通知中心", "/m/notifications"));
            return new Reply("本宿舍（" + room + "）最近一条申诉于 " + fmt(appeal.get("submitted_at"))
                    + " 提交，当前状态「" + appealStatusText(str(appeal.get("status"))) + "」。\n"
                    + "申诉结果会通过通知中心提醒，也可以回到对应告警详情查看。", links);
        }
        return Reply.of("本宿舍（" + room + "）当前没有申诉记录。\n"
                + "对告警有异议时，可以在告警详情页提交申诉，截止时间是告警后 24 小时内；也可以接着问我「怎么申诉」。");
    }

    @SuppressWarnings("unchecked")
    private static Reply summaryReply(Map<String, Object> snap, String room) {
        StringBuilder sb = new StringBuilder();
        sb.append("本宿舍（").append(room).append("）当前状态：").append(dormStatusText(str(snap.get("status"))));
        sb.append("\n· 信用分：").append(intVal(snap.get("credit_score"))).append(" 分，累计违规 ")
                .append(intVal(snap.get("violation_count"))).append(" 次");
        Object lock = snap.get("lock_until");
        sb.append("\n· 锁定：").append(lock == null ? "未锁定" : "锁定至 " + fmt(lock));
        Map<String, Object> alert = (Map<String, Object>) snap.get("latest_alert");
        if (alert != null) {
            sb.append("\n· 最近告警：").append(fmt(alert.get("ts"))).append(" ")
                    .append(alertTypeText(str(alert.get("alert_type")))).append("（")
                    .append(alertStatusText(str(alert.get("status")))).append("）");
        } else {
            sb.append("\n· 最近告警：无");
        }
        int openRepairs = intVal(snap.get("open_repairs"));
        sb.append("\n· 报修工单：").append(openRepairs > 0 ? "进行中 " + openRepairs + " 条" : "无进行中的工单");
        sb.append("\n可以继续问「我的信用分还剩多少」「我为什么断电了」「我的报修进度」。");
        List<Map<String, String>> links = new ArrayList<>();
        if (alert != null) {
            links.add(link("查看最近告警", "/m/alerts/" + longVal(alert.get("id"))));
        }
        links.add(link("打开我的报修", "/m/repairs"));
        return new Reply(sb.toString(), links);
    }

    // ---------- 按宿舍号查看（宿管/管理员/辅导员只读；学生只能看本宿舍） ----------

    public static Reply studentOtherDorm(String room) {
        String target = room == null || room.isBlank() ? "其他宿舍" : "「" + room + " 宿舍」";
        return Reply.of("学生账号只能查看本宿舍的状态，不能查看" + target + "。\n"
                + "可以问我「我的信用分还剩多少」或「我的宿舍现在什么情况」查看本宿舍状态。");
    }

    /** 宿管/管理员/辅导员按宿舍号查看某个宿舍的只读状态；学生/维修工账号会被拒绝。 */
    public static Reply staffDorm(String subtopic, Map<String, Object> snap, String role, String room) {
        boolean staff = QaCatalog.isStaffRole(role);
        if (!staff) {
            if ("repair".equals(role)) {
                return new Reply("当前登录的是维修工账号，不能查看宿舍状态；可以在维修工作台查看自己的工单。",
                        List.of(link("打开维修工作台", "/repair/workbench")));
            }
            if ("student".equals(role)) {
                return studentOtherDorm(room);
            }
            return Reply.of("当前账号不能查看宿舍状态。");
        }
        if (snap == null) {
            return Reply.of("没有找到宿舍「" + room + "」，请确认宿舍号是否正确（例如 101–405）。");
        }
        String label = str(snap.get("room_no")) + " 宿舍";
        return switch (subtopic == null ? "" : subtopic) {
            case "score" -> Reply.of(label + "当前信用分 " + intVal(snap.get("credit_score")) + " 分，累计违规 "
                    + intVal(snap.get("violation_count")) + " 次" + lockNote(snap) + "。");
            case "lock" -> staffLockReply(snap, label);
            case "alert" -> staffAlertReply(snap, label, role);
            case "repair" -> staffRepairReply(snap, label, role);
            case "appeal" -> staffAppealReply(snap, label, role);
            default -> staffSummaryReply(snap, label, role);
        };
    }

    private static String lockNote(Map<String, Object> snap) {
        Object lock = snap.get("lock_until");
        return lock == null ? "" : "，当前锁定至 " + fmt(lock);
    }

    private static Map<String, String> staffHomeLink(String role) {
        return "counselor".equals(role)
                ? link("打开辅导员概览", "/counselor/overview")
                : link("打开安全大屏", "/admin/dashboard");
    }

    private static Reply staffLockReply(Map<String, Object> snap, String label) {
        Object lock = snap.get("lock_until");
        if (lock != null) {
            return Reply.of(label + "当前处于锁定状态，锁定至 " + fmt(lock) + "。\n"
                    + "锁定期间系统不会新建告警、也不会继续扣分，到期后自动解锁；管理员也可以带理由手动解锁。");
        }
        return Reply.of(label + "当前没有被锁定，信用分 " + intVal(snap.get("credit_score")) + " 分，累计违规 "
                + intVal(snap.get("violation_count")) + " 次。");
    }

    @SuppressWarnings("unchecked")
    private static Reply staffAlertReply(Map<String, Object> snap, String label, String role) {
        Map<String, Object> alert = (Map<String, Object>) snap.get("latest_alert");
        List<Map<String, String>> links = new ArrayList<>();
        if (alert != null) {
            StringBuilder sb = new StringBuilder();
            sb.append(label).append("最近一条告警：").append(fmt(alert.get("ts"))).append("，")
                    .append(alertTypeText(str(alert.get("alert_type")))).append("（")
                    .append(levelText(str(alert.get("level")))).append("），当前状态「")
                    .append(alertStatusText(str(alert.get("status")))).append("」。");
            Object trigger = alert.get("trigger_value");
            Object threshold = alert.get("threshold");
            if (trigger != null && threshold != null) {
                sb.append("触发值 ").append(number(trigger)).append(" W，判定阈值 ")
                        .append(number(threshold)).append(" W。");
            }
            sb.append("\n当前信用分 ").append(intVal(snap.get("credit_score"))).append(" 分，累计违规 ")
                    .append(intVal(snap.get("violation_count"))).append(" 次；未闭环告警 ")
                    .append(intVal(snap.get("open_alerts"))).append(" 条。");
            if (!"counselor".equals(role)) {
                links.add(link("查看告警详情", "/admin/alerts/" + longVal(alert.get("id"))));
            }
            links.add(staffHomeLink(role));
            return new Reply(sb.toString(), links);
        }
        links.add(staffHomeLink(role));
        return new Reply(label + "最近没有告警记录，当前状态：" + dormStatusText(str(snap.get("status")))
                + "，信用分 " + intVal(snap.get("credit_score")) + " 分。", links);
    }

    @SuppressWarnings("unchecked")
    private static Reply staffRepairReply(Map<String, Object> snap, String label, String role) {
        List<Map<String, Object>> repairs = (List<Map<String, Object>>) snap.get("recent_repairs");
        List<Map<String, String>> links = new ArrayList<>();
        links.add("counselor".equals(role) ? staffHomeLink(role) : link("打开报修工单", "/admin/repairs"));
        if (repairs == null || repairs.isEmpty()) {
            return new Reply(label + "当前没有报修工单。", links);
        }
        StringBuilder sb = new StringBuilder(label + "最近的报修工单：");
        int shown = 0;
        for (Map<String, Object> ticket : repairs) {
            if (shown++ >= 3) {
                break;
            }
            sb.append("\n· 工单 #").append(longVal(ticket.get("id"))).append("（")
                    .append(repairCatText(str(ticket.get("category")))).append("）")
                    .append(fmt(ticket.get("created_at"))).append(" 提交，当前「")
                    .append(repairStatusText(str(ticket.get("status")))).append("」");
        }
        int open = intVal(snap.get("open_repairs"));
        if (open > 0) {
            sb.append("\n进行中的工单 ").append(open).append(" 条。");
        }
        return new Reply(sb.toString(), links);
    }

    @SuppressWarnings("unchecked")
    private static Reply staffAppealReply(Map<String, Object> snap, String label, String role) {
        Map<String, Object> appeal = (Map<String, Object>) snap.get("latest_appeal");
        List<Map<String, String>> links = new ArrayList<>();
        links.add("counselor".equals(role) ? staffHomeLink(role) : link("打开申诉工作台", "/admin/appeals"));
        if (appeal != null) {
            return new Reply(label + "最近一条申诉于 " + fmt(appeal.get("submitted_at")) + " 提交，当前状态「"
                    + appealStatusText(str(appeal.get("status"))) + "」。", links);
        }
        return new Reply(label + "当前没有申诉记录。", links);
    }

    @SuppressWarnings("unchecked")
    private static Reply staffSummaryReply(Map<String, Object> snap, String label, String role) {
        StringBuilder sb = new StringBuilder();
        sb.append(label).append("当前状态：").append(dormStatusText(str(snap.get("status"))));
        sb.append("\n· 信用分：").append(intVal(snap.get("credit_score"))).append(" 分，累计违规 ")
                .append(intVal(snap.get("violation_count"))).append(" 次");
        Object lock = snap.get("lock_until");
        sb.append("\n· 锁定：").append(lock == null ? "未锁定" : "锁定至 " + fmt(lock));
        Map<String, Object> alert = (Map<String, Object>) snap.get("latest_alert");
        if (alert != null) {
            sb.append("\n· 最近告警：").append(fmt(alert.get("ts"))).append(" ")
                    .append(alertTypeText(str(alert.get("alert_type")))).append("（")
                    .append(alertStatusText(str(alert.get("status")))).append("）");
        } else {
            sb.append("\n· 最近告警：无");
        }
        int openRepairs = intVal(snap.get("open_repairs"));
        sb.append("\n· 报修工单：").append(openRepairs > 0 ? "进行中 " + openRepairs + " 条" : "无进行中的工单");
        String room = str(snap.get("room_no"));
        sb.append("\n可以继续问「").append(room).append(" 宿舍的告警」「").append(room)
                .append(" 宿舍的报修」或「").append(room).append(" 宿舍的信用分」。");
        List<Map<String, String>> links = new ArrayList<>();
        if (alert != null && !"counselor".equals(role)) {
            links.add(link("查看最近告警", "/admin/alerts/" + longVal(alert.get("id"))));
        }
        links.add(staffHomeLink(role));
        return new Reply(sb.toString(), links);
    }

    // ---------- 文案映射 ----------

    public static String dormStatusText(String status) {
        return switch (status == null ? "" : status) {
            case "normal" -> "正常";
            case "warned" -> "已提醒";
            case "cut_off" -> "已分闸";
            case "locked" -> "违规锁定";
            default -> status == null || status.isBlank() ? "未知" : status;
        };
    }

    public static String alertTypeText(String type) {
        return switch (type == null ? "" : type) {
            case "resistive" -> "阻性违规电器";
            case "overload" -> "总功率超限";
            case "motor" -> "疑似电机类负荷（待复核）";
            case "leakage" -> "漏电";
            case "temp" -> "温度异常";
            case "night_anomaly" -> "夜间异常";
            default -> type == null || type.isBlank() ? "告警" : type;
        };
    }

    public static String alertStatusText(String status) {
        return switch (status == null ? "" : status) {
            case "open" -> "待处理";
            case "notified" -> "已通知";
            case "student_responded" -> "已响应";
            case "reviewing" -> "复核中";
            case "resolved" -> "已处理";
            case "closed" -> "已关闭";
            default -> status == null || status.isBlank() ? "未知" : status;
        };
    }

    private static String levelText(String level) {
        return switch (level == null ? "" : level) {
            case "urgent" -> "紧急";
            case "warn" -> "警告";
            case "info" -> "提示";
            default -> level == null || level.isBlank() ? "提示" : level;
        };
    }

    private static String repairCatText(String category) {
        return switch (category == null ? "" : category) {
            case "socket" -> "插座";
            case "trip" -> "跳闸";
            case "heat" -> "发热";
            case "other" -> "其他";
            default -> category == null || category.isBlank() ? "报修" : category;
        };
    }

    private static String repairStatusText(String status) {
        return switch (status == null ? "" : status) {
            case "open" -> "待接单";
            case "accepted" -> "已接单";
            case "processing" -> "处理中";
            case "done" -> "已完成";
            case "closed" -> "已关闭";
            default -> status == null || status.isBlank() ? "未知" : status;
        };
    }

    private static String appealStatusText(String status) {
        return switch (status == null ? "" : status) {
            case "submitted" -> "已提交";
            case "reviewing" -> "审核中";
            case "approved" -> "已通过";
            case "rejected" -> "已驳回";
            case "withdrawn" -> "已撤回";
            default -> status == null || status.isBlank() ? "未知" : status;
        };
    }

    // ---------- 工具 ----------

    private static Map<String, String> link(String label, String path) {
        Map<String, String> item = new LinkedHashMap<>();
        item.put("label", label);
        item.put("path", path);
        return item;
    }

    private static String quote(String text, int max) {
        String clean = text == null ? "" : text.replaceAll("\\s+", " ").replace('「', ' ').replace('」', ' ').trim();
        return clean.length() <= max ? clean : clean.substring(0, max) + "…";
    }

    private static String fmt(Object value) {
        LocalDateTime time = TimeUtil.toLocal(value);
        return time == null ? "" : time.format(MINUTE);
    }

    private static String str(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static int intVal(Object value) {
        return value instanceof Number number ? number.intValue() : 0;
    }

    private static long longVal(Object value) {
        return value instanceof Number number ? number.longValue() : 0L;
    }

    private static String number(Object value) {
        if (!(value instanceof Number number)) {
            return str(value);
        }
        return BigDecimal.valueOf(number.doubleValue()).stripTrailingZeros().toPlainString();
    }
}