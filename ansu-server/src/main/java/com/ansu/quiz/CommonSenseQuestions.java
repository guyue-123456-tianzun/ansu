package com.ansu.quiz;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * 出题工作台的常识题补充库：不依赖规定原文，覆盖用电安全、功率限额、漏电急救、消防与电池等常见常识。
 * 每次生成会随机抽取少量常识题（约 20%），并按课程类型侧重；选项顺序也会随机打乱。
 */
public final class CommonSenseQuestions {

    private record Raw(String course, String topic, String difficulty, String stem,
                       List<String> options, int answer, String explanation) {
    }

    private static final List<Raw> BANK = List.of(
            // ---------- 阻性负载 ----------
            new Raw("resistive", "常识·阻性负载", "easy",
                    "下列哪种电器最容易被智能控电系统识别为阻性负载？",
                    List.of("热得快", "电风扇", "笔记本电脑", "台灯"), 0,
                    "热得快属于纯阻性发热电器，功率因数接近 1，通电后功率阶跃明显。"),
            new Raw("resistive", "常识·阻性负载", "easy",
                    "智能控电系统识别阻性负载时，功率因数通常达到多少会被重点研判？",
                    List.of("0.95 及以上", "0.5 及以下", "0.7 左右", "0.8 以下"), 0,
                    "纯阻性负载的功率因数接近 1，通常达到 0.95 及以上。"),
            new Raw("resistive", "常识·阻性负载", "easy",
                    "热得快等纯阻性电器通电后，电能主要转化为什么？",
                    List.of("热能", "机械能", "化学能", "光能"), 0,
                    "纯阻性电器把电能几乎全部转化为热能，发热集中，容易引发火灾。"),
            new Raw("resistive", "常识·安全用电", "easy",
                    "发现电器插头发烫、有焦味时，正确的做法是？",
                    List.of("立即断电停用并报修", "继续使用观察一会儿", "用水冲一下再继续用", "用湿布盖住继续通电"), 0,
                    "插头发烫、焦味说明接触不良或过载，应立即断电停用并报修。"),
            new Raw("resistive", "常识·安全用电", "medium",
                    "关于插线板的使用，下列做法正确的是？",
                    List.of("放在书桌通风处，远离可燃物", "放在床铺上方便充电", "把多个插线板串联使用", "用湿手插拔插头"), 0,
                    "插线板应放在通风安全处并远离被褥等可燃物，禁止串联和湿手操作。"),
            new Raw("resistive", "常识·安全用电", "easy",
                    "吹风机使用结束后，正确的做法是？",
                    List.of("立即断电并冷却后再收纳", "直接塞进被褥里保温", "保持通电待机", "放在衣物堆上晾凉"), 0,
                    "吹风机属于发热电器，用后应立即断电并冷却，不能放在床铺或可燃物上。"),

            // ---------- 总功率 ----------
            new Raw("overload", "常识·总功率", "easy",
                    "多台小功率电器同时使用，最可能出现什么情况？",
                    List.of("总功率叠加，可能超过宿舍限额", "不会影响总功率", "电压会自动升高", "电费会降为零"), 0,
                    "多个电器同时运行会叠加总功率，超过宿舍限额就会触发保护。"),
            new Raw("overload", "常识·总功率", "medium",
                    "使用“功率转换器”“防限电插座”规避宿舍功率限额，属于什么行为？",
                    List.of("违规行为", "学校鼓励的节能措施", "正常用电方式", "没有任何影响"), 0,
                    "功率转换器、防限电插座属于规避限额的违规电器，禁止使用。"),
            new Raw("overload", "常识·总功率", "easy",
                    "宿舍发生跳闸时，首先应该怎么做？",
                    List.of("拔掉刚接入的大功率或发热电器", "立即拆开配电箱检查", "反复强行合闸", "更换更粗的保险丝"), 0,
                    "跳闸后先撤除刚接入的大功率电器，不要自行拆配电箱或强行合闸。"),
            new Raw("overload", "常识·总功率", "easy",
                    "离开宿舍时，正确的做法是？",
                    List.of("关闭非必要电器电源", "让充电器一直空载通电", "让饮水机持续加热", "让台灯整夜常亮"), 0,
                    "离开宿舍应做到人走断电，关闭非必要电器电源。"),
            new Raw("overload", "常识·总功率", "medium",
                    "关于宿舍空调等大功率设备，下列说法正确的是？",
                    List.of("学校统一配置并接入专用回路，不计入宿舍总功率限额", "可以自行购买并随意安装", "可以和电暖器同时使用", "直接插在普通插线板上即可"), 0,
                    "空调等大功率设备须由学校统一配置并接入专用回路。"),
            new Raw("overload", "常识·总功率", "medium",
                    "为什么夜间宿舍总功率限额通常比白天更低？",
                    List.of("夜间人员发现和处置险情更慢，风险更高", "夜间用电需求一定为零", "夜间电压一定更高", "夜间电器功率会自动变大"), 0,
                    "夜间人员反应和处置能力下降，火灾风险更高，因此限额通常更严格。"),

            // ---------- 漏电与温度 / 应急 ----------
            new Raw("safety", "常识·触电急救", "easy",
                    "发现有人触电时，首先应该怎么做？",
                    List.of("切断电源或用干燥绝缘物挑开电线", "直接用手把人拉拽出来", "泼水让其清醒", "先拍照留证再处理"), 0,
                    "发现有人触电应先切断电源或用干燥木棍、塑料等绝缘物挑开电线，不能直接用手拉拽。"),
            new Raw("safety", "常识·电气火灾", "easy",
                    "宿舍电器着火时，正确的灭火方式是？",
                    List.of("先切断电源，再用干粉或二氧化碳灭火器扑救", "直接泼水灭火", "用手扑打火焰", "打开门窗等火自己熄灭"), 0,
                    "电气火灾必须先切断电源，用干粉或二氧化碳灭火器扑救，严禁带电泼水。"),
            new Raw("safety", "常识·漏电保护", "easy",
                    "漏电保护器的主要作用是什么？",
                    List.of("检测漏电并切断电源，保护人身安全", "提高电器输出功率", "降低宿舍电费", "替代日常电路检查"), 0,
                    "漏电保护器能在发生漏电时快速切断电源，但不能替代日常检查与报修。"),
            new Raw("safety", "常识·电池安全", "easy",
                    "电动自行车电池应该怎样充电？",
                    List.of("在学校指定集中充电点，使用匹配的充电器", "带回宿舍房间内充电", "在宿舍楼道口充电", "从阳台飞线充电"), 0,
                    "电动车电池严禁进楼入户，应在学校指定集中充电点使用匹配充电器充电。"),
            new Raw("safety", "常识·电池安全", "easy",
                    "发现充电宝鼓包、发烫、有异味时，应该怎么做？",
                    List.of("立即停用并远离，通知宿管处理", "继续充电观察情况", "放到被褥下降温", "自己拆开检查内部"), 0,
                    "充电宝鼓包、发烫、异味说明存在热失控风险，应立即停用并远离。"),
            new Raw("safety", "常识·应急", "medium",
                    "宿舍内闻到燃气异味时，正确的做法是？",
                    List.of("关闭阀门、开窗通风，到室外拨打抢修电话", "立刻打开排气扇开关", "用打火机照明检查漏点", "留在室内打电话报警"), 0,
                    "燃气泄漏时不能开关电器或使用明火，应关阀通风并到室外求助。"),

            // ---------- 综合 ----------
            new Raw("general", "常识·合规电器", "easy",
                    "下列哪类电器属于宿舍可以正常使用的小功率合规电器？",
                    List.of("台灯、电风扇等小功率电器", "热得快", "电饭煲", "电暖器"), 0,
                    "小功率、合规、具备 3C 认证的台灯、电风扇等可以正常使用；发热大功率电器普遍禁用。"),
            new Raw("general", "常识·合规电器", "easy",
                    "购买宿舍电器时，应优先认准什么标志？",
                    List.of("国家强制性 3C 认证", "无标识低价产品", "私自改装的功率模块", "三无产品"), 0,
                    "合格电器应有 3C 认证、正规厂家和合格证，禁止三无及改装产品。"),
            new Raw("general", "常识·消防", "easy",
                    "发现火情时，应拨打的火警电话是？",
                    List.of("119", "120", "110", "122"), 0,
                    "火警电话是 119，人员受伤急救电话是 120。"),
            new Raw("general", "常识·消防安全", "easy",
                    "宿舍楼内吸烟（含电子烟）的规定是？",
                    List.of("全面禁止", "阳台上可以抽", "卫生间可以抽", "熄灯后可以抽"), 0,
                    "宿舍楼内全面禁止吸烟（含电子烟），也不得存放香烟、烟蒂、打火机等易燃物品。"),
            new Raw("general", "常识·电池安全", "easy",
                    "学生宿舍内是否可以给电动自行车电池充电？",
                    List.of("严禁在宿舍内充电", "白天可以充电", "少量可以充电", "放在阳台可以充电"), 0,
                    "电动自行车及其电池严禁进入宿舍楼、楼道和宿舍内充电。"),
            new Raw("general", "常识·消防通道", "easy",
                    "宿舍走廊、安全出口和疏散通道应该怎样管理？",
                    List.of("保持畅通，不堆放杂物和车辆", "可以堆放纸箱和自行车", "可以停放电动车", "可以上锁封闭"), 0,
                    "疏散通道、安全出口必须保持畅通，不得堆放杂物、停放车辆或上锁封闭。")
    );

    private CommonSenseQuestions() {
    }

    /** 按课程类型取常识题候选池：只取本课程对应的常识题（综合课程取全部），顺序随机。 */
    public static List<QuestionGenerator.Candidate> poolFor(String courseType, Random rnd) {
        List<QuestionGenerator.Candidate> result = new ArrayList<>();
        for (Raw raw : BANK) {
            boolean take = "general".equals(courseType) || raw.course().equals(courseType);
            if (!take) {
                continue;
            }
            result.add(toCandidate(raw, rnd));
        }
        Collections.shuffle(result, rnd);
        return result;
    }

    /** 全量常识题（任意题型）作为兜底补充。 */
    public static List<QuestionGenerator.Candidate> all(Random rnd) {
        List<QuestionGenerator.Candidate> result = new ArrayList<>();
        for (Raw raw : BANK) {
            result.add(toCandidate(raw, rnd));
        }
        Collections.shuffle(result, rnd);
        return result;
    }

    private static QuestionGenerator.Candidate toCandidate(Raw raw, Random rnd) {
        // 打乱选项顺序，避免正确答案总在同一位置
        List<Integer> order = new ArrayList<>(List.of(0, 1, 2, 3));
        Collections.shuffle(order, rnd);
        List<String> options = new ArrayList<>();
        int newAnswer = 0;
        for (int i = 0; i < order.size(); i++) {
            int src = order.get(i);
            options.add(raw.options().get(src));
            if (src == raw.answer()) {
                newAnswer = i;
            }
        }
        String quote = "常识题：" + raw.explanation();
        return new QuestionGenerator.Candidate(raw.stem(), options, newAnswer, raw.explanation(),
                quote, raw.difficulty(), raw.topic(), 0L, new ArrayList<>());
    }
}
