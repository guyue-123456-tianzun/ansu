package com.ansu.qa;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

/**
 * 规定库以外的常识性问答兜底：只覆盖常见安全常识、日常问候与基础电气概念，
 * 不替代专业意见；命中不了时返回 empty，由调用方给「未检索到依据」提示。
 */
public final class CommonsenseAnswers {

    private CommonsenseAnswers() {
    }

    public static Optional<String> answer(String rawQuestion) {
        String q = rawQuestion == null ? "" : rawQuestion.trim().toLowerCase();
        if (q.isEmpty()) {
            return Optional.empty();
        }

        if (matchesAny(q, "你好", "您好", "hi", "hello", "嗨", "在吗", "早上好", "下午好", "晚上好")) {
            return Optional.of("你好，我是小安，安宿的宿舍用电安全助手。用电规定、违规判定、跳闸恢复、报修申诉和学习测验都可以问我。");
        }
        if (matchesAny(q, "你是谁", "你叫什么", "你能做什么", "你会什么", "自我介绍", "介绍一下自己")) {
            return Optional.of("我是小安，安宿的宿舍用电安全助手。可以帮你查宿舍用电规定、解释告警与跳闸处理、说明信用分和申诉流程，也能回答一些日常安全常识。");
        }
        if (matchesAny(q, "谢谢", "感谢", "辛苦了")) {
            return Optional.of("不客气，能帮上忙就好。还有用电或报修方面的问题随时问我。");
        }
        if (matchesAny(q, "再见", "拜拜", "晚安")) {
            return Optional.of("再见，记得离寝断电、注意用电安全。");
        }

        if (matchesAny(q, "几点", "现在时间", "今天几号", "今天日期", "星期几", "周几")) {
            LocalDateTime now = LocalDateTime.now();
            return Optional.of("现在是 " + now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")) + "（本地时间）。");
        }

        // 武器与管制物品常识（含截图里的「枪」「步枪」）
        if (matchesAny(q, "步枪", "手枪", "枪支", "枪械", "仿真枪", "气枪", "子弹", "管制刀具", "匕首",
                "刀具", "弹簧刀") || q.equals("枪") || q.endsWith("枪")) {
            return Optional.of("枪械（如步枪、手枪）是以火药燃气等为动力发射弹丸的武器；在我国，枪支弹药和管制刀具属于严格管控物品，"
                    + "宿舍等校园场所通常禁止携带或存放，仿真枪、水枪等外形逼真的物品也建议不要带入，具体以学校规定和法律法规为准。");
        }

        if (matchesAny(q, "触电", "被电", "电到人", "电伤人")) {
            return Optional.of("发现有人触电，先切断电源或用干燥木棍等绝缘物挑开电线，不要直接用手拉人；脱离电源后若呼吸心跳异常，立即拨打 120 并做心肺复苏。");
        }
        if (matchesAny(q, "电气火灾", "电器着火", "插座着火", "电线着火", "电器起火")) {
            return Optional.of("电器或线路起火应先切断电源，再用干粉或二氧化碳灭火器灭火，不能带电泼水；火势较大时立即撤离并拨打 119。");
        }
        if (matchesAny(q, "湿手", "手湿")) {
            return Optional.of("湿手不要插拔插头或操作电器开关，水会导电，容易造成触电；先擦干手再操作。");
        }
        if (matchesAny(q, "电动车", "电瓶", "电池充电", "飞线充电", "平衡车")) {
            return Optional.of("电动车及电池充电存在爆燃风险：不要推进宿舍或楼道充电，不要飞线充电、不要过夜充电，应在室外或学校指定的集中充电点充电。");
        }
        if (matchesAny(q, "一氧化碳", "煤气", "燃气", "液化气")) {
            return Optional.of("怀疑燃气泄漏时，先关闭阀门、开窗通风，不要开关电器或使用明火，迅速离开现场并到室外拨打燃气抢修或 119 电话。");
        }
        if (matchesAny(q, "灭火器", "消防", "火警", "着火", "火灾", "119")) {
            return Optional.of("发现火情先保证自身安全并拨打 119；初期小火可用灭火器扑救，电气火灾要先断电，切记不要乘坐电梯、不要盲目跳楼。");
        }
        if (matchesAny(q, "急救", "120", "报警", "110")) {
            return Optional.of("紧急情况请先确保自身安全再施救：火警 119、急救 120、报警 110；说清地点和现场情况，保持电话畅通。");
        }
        if (matchesAny(q, "地震")) {
            return Optional.of("室内遇到地震，先就近躲在坚固桌子下或承重墙角，远离窗户和吊灯，震动停止后有序走楼梯撤离，不要乘电梯。");
        }
        if (matchesAny(q, "功率因数", "功率", "电压", "电流", "瓦特", "千瓦时", "度电")) {
            return Optional.of("简单理解：电压（V）是推动电流的压力，电流（A）是单位时间通过的电荷量，功率（W）= 电压 × 电流；功率因数反映电能被有效利用的比例，纯发热电器通常接近 1；1 度电 = 1 千瓦时（kWh）。");
        }
        if (matchesAny(q, "漏电保护器", "漏保", "空气开关", "断路器")) {
            return Optional.of("漏电保护器检测火线与零线电流差（剩余电流），超过整定值就跳闸保护人身安全；空气开关/断路器主要防止过载和短路，两者作用不同，不能互相替代。");
        }
        if (matchesAny(q, "插线板", "插座", "充电器", "充电宝", "手机充电")) {
            return Optional.of("插线板不要串接或放在床上、被褥旁，避免超负荷；充电器、充电宝不要长时间空载或过夜充电，发现发烫、鼓包、焦味要立即停用。");
        }
        return Optional.empty();
    }

    private static boolean matchesAny(String text, String... keywords) {
        for (String keyword : keywords) {
            if (text.contains(keyword)) {
                return true;
            }
        }
        return false;
    }
}
