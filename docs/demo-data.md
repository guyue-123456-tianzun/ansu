# 演示数据：负荷曲线为什么会空

> 2026-11-29。大屏「最近 60 分钟」曲线空白的排查记录与修复。

## 现象

102 宿舍当前功率有值（49W），但曲线区域显示「暂无功率曲线数据」。

## 原因

- 当前功率取的是 `load_record` **最后一条记录**，不管多旧；
- 曲线查询的是 `ts >= now - 60min`；
- 演示库里的负荷数据停在 **11-12 14:50**（种子生成时间），最近 60 分钟没有任何采样。

所以不是图表坏了，是演示数据过期。

## 修复

1. `DemoService.seedRecentLoad(runId)`：为 20 间宿舍各补 61 个点（最近 60 分钟，1 分钟间隔）；
2. **切场景 / reset 时自动补种**；
3. **后端启动时**若 `MAX(ts)` 超过 10 分钟未更新，自动补一段；
4. `source` 必须用 `seed`：`load_record` 有 CHECK 约束
   `source in ('uci_ih','uci_el','paddle','ampds2','mock_event','seed')`；
   最初写成 `demo_seed`，`INSERT IGNORE` 把 1220 行全部静默丢弃，日志只看到 batch 长度，容易误判成功。
5. `/api/dorms` 增加 `last_seen`；曲线为空时提示「最近 60 分钟无采样 · 最后更新 MM-DD HH:mm」。

## 验证

```sql
SELECT COUNT(*) recent, COUNT(DISTINCT dorm_id) dorms
FROM load_record WHERE ts >= NOW() - INTERVAL 60 MINUTE;
-- 1200 / 20
```

大屏选中 102：曲线绘制、无「暂无数据」提示；切换场景后仍有 1200 行。

## 注意

- 补种是「一次性补齐 + 启动兜底」，不是每秒写库；长时间挂机超过 10 分钟后重启即可刷新；
- 真实采集接入后应关闭 `demo.enabled`，避免演示数据混入；
- 补种行带 `demo_run_id`，切场景时会被清掉再重建。
