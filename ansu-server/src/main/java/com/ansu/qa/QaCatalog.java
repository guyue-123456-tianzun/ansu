package com.ansu.qa;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 小安能力目录：前端欢迎页、能力自述模板、域外拒答的支持域共用这一份，
 * 避免「说得到做不到」。学生与宿管/管理员（staff）使用不同目录。
 */
public final class QaCatalog {

    public record Capability(String key, String title, String desc, String example) {
    }

    public static final List<Capability> CAPABILITIES = List.of(
            new Capability("regulation", "查规定", "违规电器、功率限额、安全常识", "热得快算违规吗？"),
            new Capability("disposal", "看处置", "为什么跳闸、多久恢复、怎么申诉", "跳闸了怎么办？"),
            new Capability("common", "问常识", "电器着火、触电急救、湿手用电", "电器着火先做什么？"),
            new Capability("status", "看本宿舍状态", "信用分、告警、锁定与报修进度", "我的信用分还剩多少？"),
            new Capability("repair", "去报修", "插座、线路故障与工单进度", "插座坏了怎么报修？"));

    public static final List<Map<String, String>> STARTERS = List.of(
            starter("违规判定", "热得快算违规电器吗？"),
            starter("断电恢复", "跳闸了怎么办？"),
            starter("火情处置", "宿舍电器着火先做什么？"),
            starter("触电急救", "有人触电了怎么急救？"),
            starter("报修流程", "宿舍插座坏了怎么报修？"),
            starter("信用申诉", "被扣分了怎么恢复信用分？"));

    public static final List<String> SUGGESTIONS = List.of(
            "热得快算违规电器吗？", "跳闸了怎么办？", "电器着火先做什么？", "被扣分了怎么恢复信用分？");

    public static final String GREETING = "我是小安。已收录学校宿舍用电统一规定和常见电器安全常识，违规电器、功率限额、断电恢复、学习与报修都可以问我，回答会附条款依据或常识说明。";

    private static final List<Capability> STAFF_CAPABILITIES = List.of(
            new Capability("regulation", "查规定", "违规电器、功率限额、安全常识", "热得快算违规电器吗？"),
            new Capability("status", "查宿舍状态", "按宿舍号查看信用分、告警、锁定与报修，如「查看 314 宿舍状态」", "查看 314 宿舍状态"),
            new Capability("disposal", "看处置", "为什么跳闸、多久恢复、申诉与报修规则", "跳闸了怎么办？"),
            new Capability("common", "问常识", "电器着火、触电急救、湿手用电", "电器着火先做什么？"),
            new Capability("repair", "看报修", "报修流程与工单规则", "宿舍插座坏了怎么报修？"));

    private static final List<Map<String, String>> STAFF_STARTERS = List.of(
            starter("查宿舍状态", "查看 314 宿舍状态"),
            starter("查宿舍告警", "314 宿舍最近有什么告警？"),
            starter("违规判定", "热得快算违规电器吗？"),
            starter("功率限额", "宿舍分时功率限额是多少？"),
            starter("断电恢复", "跳闸了怎么办？"),
            starter("报修流程", "宿舍插座坏了怎么报修？"));

    private static final List<String> STAFF_SUGGESTIONS = List.of(
            "查看 314 宿舍状态", "314 宿舍最近有什么告警？", "热得快算违规电器吗？", "跳闸了怎么办？");

    private static final String STAFF_GREETING = "我是小安。已收录学校宿舍用电统一规定与安全常识，也能按宿舍号查看各宿舍状态（如「查看 314 宿舍状态」），回答会附条款依据或常识说明。";

    private QaCatalog() {
    }

    public static boolean isStaffRole(String role) {
        return "manager".equals(role) || "admin".equals(role) || "counselor".equals(role);
    }

    private static Map<String, String> starter(String title, String q) {
        Map<String, String> item = new LinkedHashMap<>();
        item.put("title", title);
        item.put("q", q);
        return item;
    }

    /** 编号能力清单，用于能力自述与域外拒答。 */
    public static String capabilityLines() {
        return capabilityLines(null);
    }

    public static String capabilityLines(String role) {
        List<Capability> caps = isStaffRole(role) ? STAFF_CAPABILITIES : CAPABILITIES;
        StringBuilder sb = new StringBuilder();
        int index = 1;
        for (Capability cap : caps) {
            if (index > 1) {
                sb.append('\n');
            }
            sb.append(index++).append(". ").append(cap.title()).append("：").append(cap.desc());
        }
        return sb.toString();
    }

    public static Map<String, Object> payload() {
        return payload(null);
    }

    public static Map<String, Object> payload(String role) {
        boolean staff = isStaffRole(role);
        List<Capability> caps = staff ? STAFF_CAPABILITIES : CAPABILITIES;
        List<Map<String, Object>> capList = new ArrayList<>();
        for (Capability cap : caps) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("key", cap.key());
            item.put("title", cap.title());
            item.put("desc", cap.desc());
            item.put("example", cap.example());
            capList.add(item);
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("greeting", staff ? STAFF_GREETING : GREETING);
        data.put("capabilities", capList);
        data.put("starters", staff ? STAFF_STARTERS : STARTERS);
        data.put("suggestions", staff ? STAFF_SUGGESTIONS : SUGGESTIONS);
        return data;
    }
}