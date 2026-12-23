package com.ansu.qa;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class QaRouterTest {

    private static QaService.HistoryTurn user(String text) {
        return new QaService.HistoryTurn("user", text);
    }

    private static QaService.HistoryTurn assistant(String text) {
        return new QaService.HistoryTurn("assistant", text);
    }

    @Test
    void routesSmallTalkAndCapabilityQuestionsToTemplates() {
        assertThat(QaRouter.route("你好", List.of()).intent()).isEqualTo(QaIntent.META_CAPABILITY);
        assertThat(QaRouter.route("你好", List.of()).subtopic()).isEqualTo("greeting");
        assertThat(QaRouter.route("谢谢", List.of()).subtopic()).isEqualTo("thanks");
        assertThat(QaRouter.route("再见", List.of()).subtopic()).isEqualTo("bye");
        assertThat(QaRouter.route("你能帮我什么", List.of()).intent()).isEqualTo(QaIntent.META_CAPABILITY);
        assertThat(QaRouter.route("你能帮我什么", List.of()).subtopic()).isEqualTo("capability");
        assertThat(QaRouter.route("你是谁？", List.of()).intent()).isEqualTo(QaIntent.META_CAPABILITY);
    }

    @Test
    void routesRegulationQuestionsIncludingDisposal() {
        assertThat(QaRouter.route("热得快算违规吗？", List.of()).intent()).isEqualTo(QaIntent.REGULATION_QA);
        assertThat(QaRouter.route("跳闸了怎么办？", List.of()).intent()).isEqualTo(QaIntent.REGULATION_QA);
        assertThat(QaRouter.route("信用分怎么恢复", List.of()).intent()).isEqualTo(QaIntent.REGULATION_QA);
        assertThat(QaRouter.route("怎么申诉", List.of()).intent()).isEqualTo(QaIntent.REGULATION_QA);
        assertThat(QaRouter.route("你好，我想问一下热得快算违规吗", List.of()).intent())
                .isEqualTo(QaIntent.REGULATION_QA);
    }

    @Test
    void routesAssistantDirectedTalkToMetaCapability() {
        // 对助手本人的搭话/提问：之前会掉进域外，现在按能力自述回答
        QaRouter.Decision ask = QaRouter.route("我能问你问题吗", List.of());
        assertThat(ask.intent()).isEqualTo(QaIntent.META_CAPABILITY);
        assertThat(ask.subtopic()).isEqualTo("invite");
        assertThat(QaReplies.meta("invite").text()).contains("当然可以").contains("查规定");

        assertThat(QaRouter.route("可以和你聊聊天吗？", List.of()).subtopic()).isEqualTo("invite");
        assertThat(QaRouter.route("你是机器人吗？", List.of()).subtopic()).isEqualTo("identity");
        assertThat(QaReplies.meta("identity").text()).contains("AI").contains("查规定");

        // 不抢真正的具体问题
        assertThat(QaRouter.route("能问你一下热得快算违规吗", List.of()).intent()).isEqualTo(QaIntent.REGULATION_QA);
        assertThat(QaRouter.route("今天天气怎么样？", List.of()).intent()).isEqualTo(QaIntent.OOS);
    }

    @Test
    void routesColloquialViolationQuestionsToRegulation() {
        // 「被发现了会怎么处理」这类不含设备名/条号的口语问法，应进入规定处置检索而不是被判为域外
        assertThat(QaRouter.route("被发现了会怎么处理？", List.of()).intent()).isEqualTo(QaIntent.REGULATION_QA);
        assertThat(QaRouter.route("被查到用违规电器怎么办？", List.of()).intent()).isEqualTo(QaIntent.REGULATION_QA);
        assertThat(QaRouter.route("被举报了会怎么样？", List.of()).intent()).isEqualTo(QaIntent.REGULATION_QA);
        assertThat(QaRouter.route("被没收了怎么办？", List.of()).intent()).isEqualTo(QaIntent.REGULATION_QA);
        // 口语问法同时触发「违规处理」同义扩展，检索词里带上处分/扣分等条款用词
        assertThat(QueryExpander.expand("被发现了会怎么处理？")).contains("处分").contains("扣分").contains("违规");
        // 不误伤真正的域外问题
        assertThat(QaRouter.route("今天天气怎么样？", List.of()).intent()).isEqualTo(QaIntent.OOS);
    }

    @Test
    void routesPersonalStateQuestionsToAccountStatus() {
        QaRouter.Decision score = QaRouter.route("我的信用分还剩多少？", List.of());
        assertThat(score.intent()).isEqualTo(QaIntent.ACCOUNT_STATUS);
        assertThat(score.subtopic()).isEqualTo("score");

        QaRouter.Decision alert = QaRouter.route("我为什么断电了", List.of());
        assertThat(alert.intent()).isEqualTo(QaIntent.ACCOUNT_STATUS);
        assertThat(alert.subtopic()).isEqualTo("alert");

        QaRouter.Decision lock = QaRouter.route("我是不是被锁了", List.of());
        assertThat(lock.intent()).isEqualTo(QaIntent.ACCOUNT_STATUS);
        assertThat(lock.subtopic()).isEqualTo("lock");

        QaRouter.Decision repair = QaRouter.route("我的报修进度到哪了", List.of());
        assertThat(repair.intent()).isEqualTo(QaIntent.ACCOUNT_STATUS);
        assertThat(repair.subtopic()).isEqualTo("repair");

        QaRouter.Decision appeal = QaRouter.route("我的申诉有结果了吗", List.of());
        assertThat(appeal.intent()).isEqualTo(QaIntent.ACCOUNT_STATUS);
        assertThat(appeal.subtopic()).isEqualTo("appeal");

        assertThat(QaRouter.route("我的宿舍现在什么情况", List.of()).intent())
                .isEqualTo(QaIntent.ACCOUNT_STATUS);
    }

    @Test
    void routesOutOfScopeAndGeneralChatDifferently() {
        assertThat(QaRouter.route("今天天气怎么样？", List.of()).intent()).isEqualTo(QaIntent.OOS);
        assertThat(QaRouter.route("帮我写一份周报", List.of()).intent()).isEqualTo(QaIntent.OOS);
        assertThat(QaRouter.route("食堂几点开门", List.of()).intent()).isEqualTo(QaIntent.GENERAL);
        // 常见安全常识：走通用对话（在线走模型，离线由 CommonsenseAnswers 兜底），不算域外
        assertThat(QaRouter.route("有人触电了怎么办", List.of()).intent()).isEqualTo(QaIntent.GENERAL);
    }

    @Test
    void rewritesShortFollowUpsWithPreviousUserQuestion() {
        List<QaService.HistoryTurn> history = List.of(
                user("热得快算违规吗？"), assistant("热得快属于违规电器，依据第四条。"));
        QaRouter.Decision next = QaRouter.route("那吹风机呢？", history);
        assertThat(next.intent()).isEqualTo(QaIntent.REGULATION_QA);
        assertThat(next.query()).contains("热得快").contains("吹风机");

        QaRouter.Decision accountFollowUp = QaRouter.route("那报修呢", List.of(user("我的信用分还剩多少")));
        assertThat(accountFollowUp.intent()).isEqualTo(QaIntent.ACCOUNT_STATUS);
        assertThat(accountFollowUp.subtopic()).isEqualTo("repair");
    }

    @Test
    void quotesAgeInOutOfScopeAndKeepsCapabilitiesConsistent() {
        QaReplies.Reply oos = QaReplies.outOfScope("帮我写一份周报");
        assertThat(oos.text()).contains("「帮我写一份周报」").contains("查规定").contains("看本宿舍状态");
        assertThat(oos.links()).isEmpty();

        String greeting = QaReplies.meta("greeting").text();
        String capability = QaReplies.meta("capability").text();
        assertThat(greeting).contains("查规定").contains("看本宿舍状态");
        assertThat(capability).contains("看处置").contains("去报修");
        assertThat(greeting).isNotEqualTo(capability);
    }

    @Test
    void accountTemplatesUseSnapshotAndWhitelistedLinks() {
        Map<String, Object> alert = new LinkedHashMap<>();
        alert.put("id", 42L);
        alert.put("level", "urgent");
        alert.put("alert_type", "resistive");
        alert.put("status", "open");
        alert.put("trigger_value", 800);
        alert.put("threshold", 500);
        alert.put("ts", java.time.LocalDateTime.of(2026, 12, 18, 22, 47));

        Map<String, Object> snap = new LinkedHashMap<>();
        snap.put("building_name", "1号楼");
        snap.put("room_no", "314");
        snap.put("status", "cut_off");
        snap.put("credit_score", 70);
        snap.put("violation_count", 1);
        snap.put("lock_until", null);
        snap.put("latest_alert", alert);
        snap.put("open_alerts", 1);
        snap.put("recent_repairs", List.of());
        snap.put("open_repairs", 0);
        snap.put("latest_appeal", null);

        QaReplies.Reply score = QaReplies.account("score", snap, "student");
        assertThat(score.text()).contains("1号楼 314").contains("70 分").contains("1 次");

        QaReplies.Reply alertReply = QaReplies.account("alert", snap, "student");
        assertThat(alertReply.text()).contains("阻性违规电器").contains("800 W").contains("500 W");
        assertThat(alertReply.links()).anyMatch(l -> "/m/alerts/42".equals(l.get("path")));

        QaReplies.Reply noDorm = QaReplies.account("score", null, "manager");
        assertThat(noDorm.text()).contains("没有关联宿舍");
        assertThat(noDorm.links()).anyMatch(l -> "/admin/dashboard".equals(l.get("path")));
    }

    @Test
    void routesDormNumberLookupAndStaffMetaQuestions() {
        QaRouter.Decision managerLookup = QaRouter.route("我作为管理人员想查看314宿舍状态", List.of());
        assertThat(managerLookup.intent()).isEqualTo(QaIntent.ACCOUNT_STATUS);
        assertThat(managerLookup.subtopic()).isEqualTo("dorm:314:");

        assertThat(QaRouter.route("查看314宿舍状态", List.of()).subtopic()).isEqualTo("dorm:314:");
        assertThat(QaRouter.route("314宿舍最近有什么告警", List.of()).subtopic()).isEqualTo("dorm:314:alert");
        assertThat(QaRouter.route("314宿舍的报修进度", List.of()).subtopic()).isEqualTo("dorm:314:repair");
        assertThat(QaRouter.route("314宿舍信用分还剩多少", List.of()).subtopic()).isEqualTo("dorm:314:score");

        // 规定类问法不能被当成宿舍状态查询
        assertThat(QaRouter.route("314宿舍能用热得快吗", List.of()).intent()).isEqualTo(QaIntent.REGULATION_QA);
        assertThat(QaRouter.route("300W 的电器算违规吗", List.of()).intent()).isEqualTo(QaIntent.REGULATION_QA);

        QaRouter.Decision adminMeta = QaRouter.route("管理员该怎么用", List.of());
        assertThat(adminMeta.intent()).isEqualTo(QaIntent.META_CAPABILITY);
        assertThat(adminMeta.subtopic()).isEqualTo("capability");
    }

    @Test
    void staffCatalogAndDormRepliesAreRoleAware() {
        Map<String, Object> payload = QaCatalog.payload("manager");
        assertThat(payload.get("capabilities").toString()).contains("查宿舍状态").contains("查看 314 宿舍状态");
        assertThat(payload.get("starters").toString()).contains("查看 314 宿舍状态");
        assertThat(QaCatalog.payload("student").get("capabilities").toString()).contains("看本宿舍状态");

        String meta = QaReplies.meta("capability", "manager").text();
        assertThat(meta).contains("查看 314 宿舍状态").doesNotContain("看本宿舍状态");

        QaReplies.Reply noDorm = QaReplies.account("score", null, "manager");
        assertThat(noDorm.text()).contains("没有关联宿舍").contains("查看 314 宿舍状态");

        Map<String, Object> alert = new LinkedHashMap<>();
        alert.put("id", 42L);
        alert.put("level", "urgent");
        alert.put("alert_type", "resistive");
        alert.put("status", "open");
        alert.put("trigger_value", 800);
        alert.put("threshold", 500);
        alert.put("ts", java.time.LocalDateTime.of(2026, 12, 18, 22, 47));
        Map<String, Object> snap = new LinkedHashMap<>();
        snap.put("building_name", "1号楼");
        snap.put("room_no", "314");
        snap.put("status", "cut_off");
        snap.put("credit_score", 70);
        snap.put("violation_count", 1);
        snap.put("lock_until", null);
        snap.put("latest_alert", alert);
        snap.put("open_alerts", 1);
        snap.put("recent_repairs", List.of());
        snap.put("open_repairs", 0);
        snap.put("latest_appeal", null);

        QaReplies.Reply staff = QaReplies.staffDorm(null, snap, "manager", "314");
        assertThat(staff.text()).contains("314 宿舍").contains("70 分").contains("阻性违规电器");
        assertThat(staff.links()).anyMatch(l -> "/admin/alerts/42".equals(l.get("path")));
        assertThat(staff.links()).anyMatch(l -> "/admin/dashboard".equals(l.get("path")));

        QaReplies.Reply student = QaReplies.staffDorm(null, snap, "student", "314");
        assertThat(student.text()).contains("只能查看本宿舍");

        QaReplies.Reply missing = QaReplies.staffDorm(null, null, "manager", "999");
        assertThat(missing.text()).contains("没有找到宿舍");
    }
}