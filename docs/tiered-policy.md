# 分层处置：警告 / 严重 / 低信用整改

> 2026-12-01。替代旧规则「所有阻性告警等 5 秒统一分闸」。

## 1. 三档规则

| 档位 | 触发 | 处置 | 恢复 |
|---|---|---|---|
| **警告** warning | 阻性特征成立，功率 ≥ 当前时段处置线（白天 500W / 夜间 400W），但 < 800W | 记录告警、扣 **5** 分、**不断电**；通知学生完成安全学习 | 学习通过后清除告警；不学习则保持警告 |
| **严重** severe | 阻性特征成立，功率 ≥ **800W** | **立即分闸**、扣 **30** 分、通知学生与管理员 | 只有安全学习通过或申诉通过才恢复；**不自动恢复** |
| **低信用整改** minor | 警告扣分后信用分 < **60** | 立即分闸、进入整改、通知管理员 | 学习通过或申诉通过才恢复；**不自动恢复** |

- 阻性特征仍需同时满足：`PF ≥ 0.95`、阶跃 ≥ 300W、持续 ≥ 3s。
- 总功率超限、漏电、温度仍走原 `overload / leakage / temp` 通知，不因本规则误分闸。
- 严重档不再等 5 秒；警告档不进入 5 秒倒计时。

## 2. 配置

`ansu-server/src/main/resources/thresholds.yaml`：

```yaml
version: "2026.12.1"
resistive:
  cutoff_w: 500          # 白天警告起点
  night_cutoff_w: 400    # 夜间警告起点
  severe_w: 800          # 严重档，立即分闸
  severe_restore: learning
  credit_restore_w: 60   # 低于此分转整改
credit:
  warning_delta: -5
  severe_delta: -30
  violation_delta: [-8, -12, -20]  # 旧 5 秒路径保留
```

## 3. 数据模型

- Flyway `V8__tiered_enforcement.sql`
  - `alert_log.tier`：`warning / severe / minor / notice`
  - `dorm.restore_mode`：`learning` 表示必须学习/申诉，`NULL` 表示可自动恢复
- `AlertScheduler.recoverCutOff` 只处理 `restore_mode IS NULL` 的 `cut_off`，整改中的宿舍不会被 30 秒任务自动恢复。
- `LearningService` 通过后清空 `restore_mode`；`AppealService` 通过、管理员解锁同样清空。

## 4. 学生端

- 告警详情顶部状态：
  - 警告：`警告` +「已记录用电警告，本次未分闸 / 完成安全学习后消除」
  - 严重：`待整改` +「已分闸，需完成安全学习或申诉后恢复 / 不会自动恢复」
- 响应时长：严重显示 **立即**，警告显示 5.0s；信用影响显示实际扣分（-5 / -30）。
- 「已撤除」：
  - 警告：只撤负载，保持 `warned`，提示完成学习；
  - 严重/整改：不返回 30 秒倒计时，返回 `learning_required=true`。
- 操作区保留「安全学习」「提交申诉」；申诉通过回滚扣分并恢复。

## 5. 演示

新增设备 `heater_650`（650W，PF 0.98，阶跃 620）用于验证警告档：

```bash
# 严重：立即分闸
POST /api/demo/inject {"dormId":314,"device":"kettle_800","durationS":8}

# 警告：不断电
POST /api/demo/inject {"dormId":314,"device":"heater_650","durationS":8}
```

## 6. 已验证

```
812W → tier=severe, status=cut_off, credit 100→70, restore_mode=learning
650W → tier=warning, status=warned, credit 100→95, restore_mode=NULL
650W + 初始信用 63 → credit 58, status=cut_off, tier=minor, restore_mode=learning
整改后等待 35s → 仍为 cut_off/learning，未被自动恢复任务带走
学生端 → 待整改 / 不会自动恢复 / 需学习或申诉
```

## 7. 边界

- 严重档固定扣 30，不叠加 24h 第 1/2/3 次序列；旧 5 秒路径的 -8/-12/-20 仍保留给历史告警。
- 警告档不强制断电，但会持续保留 `warned`，学习通过才清除。
- 低信用整改按「警告扣分后 <60」触发；如果一次严重违规直接扣到 60 以下，仍按严重档处理，二者都进入学习/申诉恢复。
- 阈值可按学校规定调整，但需同步更新 `threshold_version` 与答辩说明。
