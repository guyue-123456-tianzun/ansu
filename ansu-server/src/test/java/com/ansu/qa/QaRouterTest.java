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
}