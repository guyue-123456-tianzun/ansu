# 负荷波形特征原型（PF / THD / 涌流 / V-I 轨迹）

> 目的：验证“一个插座接多台正常电器，总功率超过 800W”时，能否不靠总功率误判，
> 而是靠**事件波形签名**区分违规阻性电器与电脑/显示器/吹风机。

## 1. 数据说明（重要）

- **基线**：`data/baseline314.tsv`，从现有 `load_record` 导出的 314 宿舍 90 分钟合成数据（592 条，32–70W，PF 0.98）。
- **波形**：10kHz 电压/电流物理模型合成，不是真实电表录波；用于验证特征和判定流程。
- 现有 `load_record` 只有 `p_active_kw`、`pf`，**没有原始波形**，所以无法从历史数据反推 THD/谐波；本原型补的是“如果采到波形，应该怎么算”。

## 2. 运行

```bash
cd prototype/waveform
../../ansu-ai/.venv/Scripts/python.exe prototype.py
```

输出在 `out/`：6 张 PNG + `results.json`。

## 3. 特征怎么来

每个 200ms 窗口（10 个工频周期）：

```text
Vrms = sqrt(mean(v^2))
Irms = sqrt(mean(i^2))
P    = mean(v*i)
S    = Vrms * Irms
PF   = P / S

FFT(i * hann) → I1, I3, I5, I7 ...
THD  = sqrt(I2^2 + ... + I40^2) / I1
涌流 = 启动前 10ms Irms / 稳态 200–400ms Irms
```

判定不看总功率，而看**最近约 5 秒的新增阶跃 + PF + THD + 涌流**：

- 阻性违规：PF ≥ 0.985、THD < 6%、涌流 < 1.4；
- 电脑 PFC：PF 较高但 THD 通常 8–30%、有涌流；
- 电机（吹风机）：PF 偏低、THD 高、涌流大；
- 混合负载：PF 高但 THD 落在中间区间，标记“待复核”，不直接分闸。

## 4. 结果

| 场景 | 只看阶跃（现行） | 波形签名 |
|---|---|---|
| 正常多设备累计约 1.1kW | 电脑 500W 阶跃误报**警告** | 电脑/显示器/台灯均**正常** |
| 热得快 800W | 严重档 | 严重档 |
| 电水壶 1500W | 严重档 | 严重档 |
| 吹风机 1800W | 严重档 | **过载提示**，不按阻性违规 |
| 先后两台 400W 热得快 | 单次 400W **都漏报** | 同签名累计 800W，**严重档** |
| 电脑 500W + 热得快 800W 同时 | 严重档 | **混合/待复核**（单总表有歧义） |
| 同一时刻：插座 A 电脑 / 插座 B 热得快 | 总表只能看到一个 1.3kW 混合事件 | **A 正常、B 严重档**；总表待复核 |

结论：

- 正常多设备超过 800W 不再因为“总功率高”被误杀；
- 单台热得快、电水壶能稳定识别；
- 吹风机不会被当成阻性违规；
- 先后两台小功率热得快可以通过**同签名事件累计**升级；
- 同时接入电脑和热得快：单总表是混合签名，必须“待复核”；如果电脑和热得快在**不同插座**，插座级可以分别判为正常和严重。

## 5. 图

![PF/THD 签名](out/01_pf_thd_signatures.png)

![电流波形](out/02_current_waveforms.png)

![场景功率](out/03_scenario_power.png)

![特征散点](out/04_feature_scatter.png)

![决策对比](out/05_decision_table.png)

![V-I 轨迹](out/06_vi_trajectory.png)

![插座级对比](out/07_socket_vs_dorm.png)

## 6. 参考的获奖项目与开源方案

### 获奖项目

1. **东南大学全球校友创新创业大赛一等奖：电流指纹**  
   把电流指纹芯片放进插座，采电流频谱 + 深度学习识别电器；公开报道识别率 99.4%。  
   <https://news.seu.edu.cn/2021/0612/c5541a374766/page.htm>
2. **2024 贵州省科技进步一等奖：电力指纹**  
   1 秒识别设备类型，重点解决混合电流分离、相似电热设备区分、边缘算力。  
   <https://m.toutiao.com/article/7571667569879515711>
3. **第五届 i 创杯特等奖：基于 NILM 的消防安全预警**  
   电流指纹在终端计算，面向 500+ 企事业单位。  
   <https://www.peopleapp.com/rmharticle/30012981959>
4. **移远校园挑战赛：宿舍用电监测终端**  
   PZEM-004T + 继电器 + MQTT + 网页看板；工程落地完整，但 PZEM 只有 RMS/PF，没有波形指纹。  
   <https://forumschinese.quectel.com/t/topic/16878>

共同点：**都是插座/终端侧电流指纹，不是单宿舍总功率阈值**。

### 开源评估（是否可直接用）

| 项目 | 许可 | 能做什么 | 对本项目 |
|---|---|---|---|
| [NILMTK](https://github.com/nilmtk/nilmtk) | Apache-2.0 | 低频负荷分解、数据集、指标、基准算法 | 可复用评估框架；不做高频谐波/波形，不能直接解决本问题 |
| [PLAID 2018](https://figshare.com/articles/dataset/PLAID_-_A_Voltage_and_Current_Measurement_Dataset_for_Plug_Load_Appliance_Identification_in_Households/10084619/2) | CC BY 4.0 | 30kHz 电压/电流，11 类电器 | 可用来训练 V-I 轨迹分类器；需要标注数据与训练 |
| [NILM_with_PLAID_dataset](https://github.com/Henry-2000/NILM_with_PLAID_dataset) | GPLv2 | V-I 轨迹 CNN；单电器分类报告 99% | 代码是 GPLv2，直接并入需开源；可参考方法/用数据集自训 |
| [xai-nilm](https://github.com/arx7ti/xai-nilm) | MIT | 高频事件检测 + 8 个傅里叶特征 + XGBoost，论文报告 90% | 代码标注“接收后上传最终版”，目前不完整；适合参考特征与流程 |
| [DeepDFML-NILM](https://github.com/LucasNolasco/DeepDFML-NILM) | 研究代码 | 高频 CNN 多标签 | 依赖 LIT 数据集，工程集成成本高 |
| [ESPHome PZEM-004T](https://github.com/solarssk/esphome-pzemac004t) | 开源配置 | 电压/电流/功率/PF，Modbus | 只有标量，**不能做谐波/波形指纹**；需要 ADE9000/ATM90E32 或自建 ADC |

**结论：没有可以直接 drop-in 的开源方案。** NILMTK 解决的是低频分解；PLAID 是数据集/训练范式；xai-nilm 代码未完整；PZEM 硬件不给波形。能直接复用的是：

- **PLAID 数据集**（CC BY 4.0）训练 V-I/频域分类器；
- **NILMTK** 的数据集/指标/评估流程；
- **xai-nilm 的特征设计**（FIT-PS、8 个傅里叶特征、XGBoost）；
- **事件驱动 + 边缘特征**的架构，而不是把原始波形全量传后端。

## 7. 实用建议（按成本排序）

1. **最低成本、最可靠：插座级/工位级计量**  
   每个床位或每个插排单独计量，直接消掉“多台设备混在一起”的歧义；用 ESP32 + 计量 IC + MQTT，复用开源 ESPHome/PZEM 工程。
2. **单宿舍总表 + 事件波形**  
   只在事件前后采 2 秒波形，边缘提取 PF/THD/涌流/V-I，上传特征；可识别单台违规电器，混合负载标“待复核”。本原型即此路线。
3. **纯总功率阈值**  
   只能做回路过载保护，不能做违规电器识别；不建议作为答辩主算法。

> 单总表无法可靠拆分**同时启动**的多台未知电器；这是 NILM 的研究难点，不是调参能解决的。获奖项目也都是把指纹做到插座/终端侧。
