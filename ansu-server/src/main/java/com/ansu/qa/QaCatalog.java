package com.ansu.qa;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 小安能力目录：前端欢迎页、能力自述模板、域外拒答的支持域共用这一份，
 * 避免「说得到做不到」。
 */
public final class QaCatalog {

    public record Capability(String key, String title, String desc, String example) {
    }

    public static final List<Capability> CAPABILITIES = List.of(
            new Capability("regulation", "查规定", "违规电器、处罚依据、信用恢复", "热得快算违规吗？"),
            new Capability("status", "看本宿舍状态", "信用分、告警、锁定与报修进度", "我的信用分还剩多少？"),
            new Capability("disposal", "看处置", "为什么跳闸、多久恢复、怎么申诉", "跳闸了怎么办？"),
            new Capability("repair", "去报修", "插座、线路故障与工单进度", "插座坏了怎么报修？"));

    public static final List<Map<String, String>> STARTERS = List.of(
            starter("违规判定", "热得快算违规吗？"),
            starter("断电恢复", "跳闸了怎么办？"),
            starter("本宿舍状态", "我的信用分还剩多少？"),
            starter("报修流程", "插座坏了怎么报修？"));

    public static final List<String> SUGGESTIONS = List.of(
            "热得快算违规吗？", "跳闸了怎么办？", "我的信用分还剩多少？");

    public static final String GREETING = "我是小安。用电、申诉、报修、本宿舍状态都可以问我，回答会附上规定依据。";

    private QaCatalog() {
    }

    private static Map<String, String> starter(String title, String q) {
        Map<String, String> item = new LinkedHashMap<>();
        item.put("title", title);
        item.put("q", q);
        return item;
    }

    /** 编号能力清单，用于能力自述与域外拒答。 */
    public static String capabilityLines() {
        StringBuilder sb = new StringBuilder();
        int index = 1;
        for (Capability cap : CAPABILITIES) {
            if (index > 1) {
                sb.append('\n');
            }
            sb.append(index++).append(". ").append(cap.title()).append("：").append(cap.desc());
        }
        return sb.toString();
    }

    public static Map<String, Object> payload() {
        List<Map<String, Object>> caps = new ArrayList<>();
        for (Capability cap : CAPABILITIES) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("key", cap.key());
            item.put("title", cap.title());
            item.put("desc", cap.desc());
            item.put("example", cap.example());
            caps.add(item);
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("greeting", GREETING);
        data.put("capabilities", caps);
        data.put("starters", STARTERS);
        data.put("suggestions", SUGGESTIONS);
        return data;
    }
}