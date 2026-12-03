"""安宿 · 负荷波形特征原型

用现有 load_record 的合成基线，叠加不同电器的物理波形模型，
演示两件事：
1. 为什么“总功率 > 800W”不能直接判违规；
2. PF 曲线、THD、涌流如何把热得快和电脑区分开。

注意：波形是 10kHz 物理模型合成，不是真实电表录波；
基线功率来自 data/baseline314.tsv（现有合成数据）。
"""

from __future__ import annotations

import csv
import json
import math
from dataclasses import dataclass, asdict
from pathlib import Path

import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
import numpy as np

plt.rcParams["font.sans-serif"] = ["Microsoft YaHei", "SimHei", "DejaVu Sans"]
plt.rcParams["axes.unicode_minus"] = False

ROOT = Path(__file__).resolve().parent
DATA = ROOT / "data" / "baseline314.tsv"
OUT = ROOT / "out"
OUT.mkdir(exist_ok=True)

FS = 10_000
F0 = 50.0
V_RMS = 230.0
DURATION = 30.0
WINDOW = 0.2  # 10 个工频周期


@dataclass(frozen=True)
class DeviceSpec:
    key: str
    name: str
    power_w: float
    pf: float          # 目标位移功率因数
    thd: float         # 目标电流 THD
    phase_deg: float
    inrush: float      # 启动电流倍数
    inrush_ms: float
    color: str


DEVICES = {
    "heater": DeviceSpec("heater", "热得快 800W", 800, 0.999, 0.015, 0, 1.05, 0, "#d94841"),
    "kettle": DeviceSpec("kettle", "电水壶 1500W", 1500, 0.999, 0.025, 0, 1.1, 0, "#e07a3f"),
    "heater400": DeviceSpec("heater400", "热得快 400W", 400, 0.999, 0.015, 0, 1.05, 0, "#f08a7f"),
    "pc": DeviceSpec("pc", "台式机 500W（PFC）", 500, 0.98, 0.16, 12, 2.6, 18, "#2f6fed"),
    "pc2": DeviceSpec("pc2", "第二台电脑 450W（PFC）", 450, 0.98, 0.17, 12, 2.6, 18, "#5b8def"),
    "monitor": DeviceSpec("monitor", "显示器 120W", 120, 0.62, 0.72, 42, 3.0, 12, "#8a63d2"),
    "lamp": DeviceSpec("lamp", "台灯 20W", 20, 0.90, 0.30, 20, 1.8, 8, "#2d9b6f"),
    "dryer": DeviceSpec("dryer", "吹风机 1800W", 1800, 0.82, 0.22, 35, 4.2, 45, "#b25c9e"),
}


def load_baseline() -> tuple[np.ndarray, np.ndarray]:
    """现有合成负荷基线；压缩到 30 秒展示，保留原始波动形状。"""
    rows = []
    with DATA.open(encoding="utf-8") as fh:
        for row in csv.DictReader(fh, delimiter="\t"):
            rows.append((float(row["p_active_kw"]) * 1000.0, float(row["pf"])))
    if not rows:
        return np.array([0.0, DURATION]), np.array([50.0, 50.0])
    powers = np.array([r[0] for r in rows])
    t = np.linspace(0, DURATION, len(powers))
    return t, powers


BASE_T, BASE_P = load_baseline()


def base_current(t: np.ndarray) -> np.ndarray:
    p = np.interp(t, BASE_T, BASE_P)
    irms = p / (V_RMS * 0.98)
    phi = math.acos(0.98)
    return math.sqrt(2) * irms * np.sin(2 * math.pi * F0 * t - phi)


def device_current(t: np.ndarray, spec: DeviceSpec, start: float) -> np.ndarray:
    """用基波 + 3/5/7 次谐波构造电流；启动阶段叠加指数涌流。"""
    dt = t - start
    mask = dt >= 0
    irms = spec.power_w / (V_RMS * spec.pf)
    phi = math.radians(spec.phase_deg)
    a3 = spec.thd * 0.70
    a5 = spec.thd * 0.48
    a7 = spec.thd * 0.28
    w = 2 * math.pi * F0
    wave = (
        np.sin(w * dt - phi)
        + a3 * np.sin(3 * w * dt - 3 * phi + 0.25)
        + a5 * np.sin(5 * w * dt - 5 * phi + 0.5)
        + a7 * np.sin(7 * w * dt - 7 * phi + 0.8)
    )
    envelope = np.ones_like(dt)
    if spec.inrush > 1.01:
        tau = max(spec.inrush_ms / 1000.0, 1e-4)
        envelope = 1 + (spec.inrush - 1) * np.exp(-np.maximum(dt, 0) / tau)
    return np.where(mask, math.sqrt(2) * irms * wave * envelope, 0.0)


def build_waveform(events: list[tuple[float, str]], seed: int = 7):
    t = np.arange(0, DURATION, 1 / FS)
    rng = np.random.default_rng(seed)
    v = math.sqrt(2) * V_RMS * np.sin(2 * math.pi * F0 * t)
    i = base_current(t)
    for start, key in events:
        i = i + device_current(t, DEVICES[key], start)
    v = v + rng.normal(0, 0.25, v.shape)
    i = i + rng.normal(0, 0.004 * max(1.0, np.sqrt(np.mean(i ** 2))), i.shape)
    return t, v, i


def spectrum(i: np.ndarray, fs: int = FS):
    win = np.hanning(len(i))
    spec = np.fft.rfft(i * win)
    freqs = np.fft.rfftfreq(len(i), 1 / fs)
    return freqs, np.abs(spec)


def features(v: np.ndarray, i: np.ndarray) -> dict:
    vrms = float(np.sqrt(np.mean(v ** 2)))
    irms = float(np.sqrt(np.mean(i ** 2)))
    p = float(np.mean(v * i))
    s = vrms * irms
    pf = p / s if s else 0.0
    crest = float(np.max(np.abs(i)) / irms) if irms else 0.0

    freqs, mag = spectrum(i)
    fundamental = 50.0
    bin_hz = freqs[1] - freqs[0]
    i1 = float(mag[np.argmin(np.abs(freqs - fundamental))])
    harmonics = []
    for h in range(2, 41):
        harmonics.append(float(mag[np.argmin(np.abs(freqs - fundamental * h))]))
    thd = math.sqrt(sum(x * x for x in harmonics)) / i1 if i1 else 0.0
    h3 = harmonics[0] / i1 if i1 else 0.0
    h5 = harmonics[2] / i1 if i1 else 0.0
    h7 = harmonics[4] / i1 if i1 else 0.0
    return {
        "vrms": round(vrms, 2),
        "irms": round(irms, 3),
        "p_w": round(p, 1),
        "pf": round(pf, 4),
        "thd": round(thd, 4),
        "h3": round(h3, 4),
        "h5": round(h5, 4),
        "h7": round(h7, 4),
        "crest": round(crest, 3),
    }


def window_at(t, v, i, center, width=WINDOW) -> dict:
    a = np.searchsorted(t, center - width / 2)
    b = np.searchsorted(t, center + width / 2)
    return features(v[a:b], i[a:b])


def event_features(t, v, i, start: float) -> dict:
    before = window_at(t, v, i, start - 0.15)
    after = window_at(t, v, i, start + 0.32)
    step = after["p_w"] - before["p_w"]
    # 启动 10ms 与稳态 200-400ms 的电流 RMS 比
    a0, a1 = np.searchsorted(t, start), np.searchsorted(t, start + 0.01)
    b0, b1 = np.searchsorted(t, start + 0.2), np.searchsorted(t, start + 0.4)
    ir0 = np.sqrt(np.mean(i[a0:a1] ** 2)) if a1 > a0 else 0
    ir1 = np.sqrt(np.mean(i[b0:b1] ** 2)) if b1 > b0 else 0
    inrush = float(ir0 / ir1) if ir1 else 1.0
    out = dict(after)
    out.update({
        "step_w": round(step, 1),
        "inrush": round(inrush, 2),
    })
    return out


def classify(f: dict) -> str:
    """只用波形特征，不用功率绝对值。阈值来自本原型的特征分布。"""
    if f["inrush"] >= 2.2 and f["pf"] < 0.94:
        return "motor"
    if f["pf"] >= 0.98 and 0.035 <= f["thd"] < 0.10 and f["inrush"] < 1.8:
        return "mixed"
    if f["pf"] >= 0.985 and f["thd"] < 0.06 and f["inrush"] < 1.4:
        return "resistive"
    if f["pf"] >= 0.93 and 0.06 <= f["thd"] < 0.28:
        return "pc_pfc"
    if f["thd"] >= 0.4:
        return "smps"
    return "uncertain"


SCENARIOS = {
    "normal_multi": {
        "title": "正常多设备：电脑 + 显示器 + 台灯 + 第二台电脑",
        "events": [(4.0, "monitor"), (8.0, "pc"), (13.0, "lamp"), (18.0, "pc2")],
        "expect": "不应误判违规；总功率约 1.1kW",
    },
    "heater": {
        "title": "违规电器：热得快 800W",
        "events": [(8.0, "heater")],
        "expect": "阻性签名，严重档",
    },
    "kettle": {
        "title": "违规电器：电水壶 1500W",
        "events": [(8.0, "kettle")],
        "expect": "阻性签名，严重档",
    },
    "dryer": {
        "title": "大功率电机：吹风机 1800W",
        "events": [(8.0, "dryer")],
        "expect": "电机签名，回路过载提示，不按阻性违规",
    },
    "two_heaters": {
        "title": "先后两台 400W 热得快",
        "events": [(6.0, "heater400"), (11.0, "heater400")],
        "expect": "单次阶跃 400W 不够，但同签名累计 800W 应升级",
    },
    "mixed": {
        "title": "电脑 500W + 热得快 800W 同时接入",
        "events": [(8.0, "pc"), (8.0, "heater")],
        "expect": "混合签名，单总表存在歧义，推荐插座级计量",
    },
}


def evaluate_scenario(name: str, spec: dict, seed: int = 7) -> dict:
    t, v, i = build_waveform(spec["events"], seed=seed)
    events = []
    grouped = {}
    for start, key in spec["events"]:
        grouped.setdefault(start, []).append(key)
    for start, keys in grouped.items():
        f = event_features(t, v, i, start)
        label = classify(f)
        # 现行“只看阶跃”的规则
        if f["step_w"] >= 800:
            base_decision = "严重档"
        elif f["step_w"] >= 500:
            base_decision = "警告档"
        else:
            base_decision = "不判违规"
        # 签名规则
        if label == "resistive" and f["step_w"] >= 500:
            sig_decision = "严重档" if f["step_w"] >= 800 else "警告档"
        elif label == "motor":
            sig_decision = "过载提示"
        elif label == "mixed":
            sig_decision = "混合/待复核"
        elif label == "smps":
            sig_decision = "正常（小功率电源）"
        elif label == "pc_pfc":
            sig_decision = "正常（电脑）"
        elif label == "mixed":
            sig_decision = "混合/待复核"
        else:
            sig_decision = "正常"
        events.append({
            "start_s": start,
            "device": " + ".join(DEVICES[k].name for k in keys),
            "features": f,
            "signature": label,
            "baseline_rule": base_decision,
            "signature_rule": sig_decision,
        })

    # 同签名事件在 10 秒内累计（解决两台 400W 热得快）
    resistive = [e for e in events if e["signature"] == "resistive"]
    if len(resistive) >= 2:
        total_step = sum(e["features"]["step_w"] for e in resistive)
        if total_step >= 800:
            for e in resistive:
                e["signature_rule"] = "严重档（同签名累计）"

    return {"name": name, "title": spec["title"], "expect": spec["expect"],
            "events": events, "waveform": (t, v, i)}


def evaluate_socket_demo():
    """同一时刻：插座 A 接电脑，插座 B 接热得快；对比单总表与插座级。"""
    t = np.arange(0, DURATION, 1 / FS)
    rng = np.random.default_rng(21)
    v = math.sqrt(2) * V_RMS * np.sin(2 * math.pi * F0 * t)
    base = base_current(t)
    i_pc = base + device_current(t, DEVICES["pc"], 8.0)
    i_heater = device_current(t, DEVICES["heater"], 8.0)
    i_total = i_pc + i_heater

    def decision(f, step):
        label = classify(f)
        if label == "resistive" and step >= 500:
            return label, "严重档" if step >= 800 else "警告档"
        if label == "motor":
            return label, "过载提示"
        if label == "mixed":
            return label, "混合/待复核"
        if label == "pc_pfc":
            return label, "正常（电脑）"
        if label == "smps":
            return label, "正常（小功率电源）"
        return label, "待复核"

    rows = []
    for name, current in [("插座 A：电脑", i_pc), ("插座 B：热得快", i_heater),
                          ("宿舍总表：叠加", i_total)]:
        f = event_features(t, v, current, 8.0)
        label, action = decision(f, f["step_w"])
        rows.append({"name": name, "features": f, "signature": label, "decision": action})

    fig, axes = plt.subplots(2, 1, figsize=(13, 6.2), sharex=True,
                             gridspec_kw={"height_ratios": [1.25, 1]})
    step = int(FS * 0.1)
    for ax, name, current, color in [
            (axes[0], "插座 A", i_pc, "#2f6fed"),
            (axes[0], "插座 B", i_heater, "#d94841"),
            (axes[1], "宿舍总表", i_total, "#7a5b12")]:
        p = []
        ts = []
        for a in range(0, len(t) - step, step):
            b = a + step
            p.append(float(np.mean(v[a:b] * current[a:b])))
            ts.append((t[a] + t[b]) / 2)
        ax.plot(ts, p, color=color, lw=1.4, label=name)
    axes[0].axvline(8.0, color="#555", ls="--", lw=1)
    axes[0].set_title("插座级：A 电脑 500W、B 热得快 800W，各自事件签名清晰")
    axes[1].axvline(8.0, color="#555", ls="--", lw=1)
    axes[1].set_title("宿舍总表：同一时刻叠加成 1.3kW 混合事件，无法直接拆成两台")
    for ax in axes:
        ax.set_ylabel("功率 W")
        ax.grid(alpha=0.2)
        ax.legend(fontsize=8, loc="upper left")
    axes[1].set_xlabel("时间（s）")
    fig.tight_layout()
    fig.savefig(OUT / "07_socket_vs_dorm.png", dpi=160)
    plt.close(fig)
    return rows


def plot_device_signatures():
    fig, axes = plt.subplots(1, 2, figsize=(13, 4.8))
    keys = ["heater", "kettle", "pc", "monitor", "lamp", "dryer"]
    pfs, thds, labels = [], [], []
    for key in keys:
        t, v, i = build_waveform([(2.0, key)], seed=11)
        f = window_at(t, v, i, 2.4)
        pfs.append(f["pf"])
        thds.append(f["thd"] * 100)
        labels.append(DEVICES[key].name)
    colors = [DEVICES[k].color for k in keys]

    axes[0].barh(labels, pfs, color=colors, alpha=0.85)
    axes[0].axvline(0.985, color="#d94841", ls="--", lw=1.2, label="阻性签名阈值 PF≥0.985")
    axes[0].set_xlim(0, 1.05)
    axes[0].set_xlabel("总功率因数 PF")
    axes[0].set_title("PF：热得快/电水壶接近 1，电脑与吹风机偏离")
    axes[0].legend(fontsize=8, loc="lower right")
    axes[0].grid(axis="x", alpha=0.2)

    axes[1].barh(labels, thds, color=colors, alpha=0.85)
    axes[1].axvline(6, color="#d94841", ls="--", lw=1.2, label="阻性签名阈值 THD<6%")
    axes[1].set_xlabel("电流 THD（%）")
    axes[1].set_title("THD：热得快很低，开关电源/电机明显更高")
    axes[1].legend(fontsize=8, loc="lower right")
    axes[1].grid(axis="x", alpha=0.2)
    fig.tight_layout()
    fig.savefig(OUT / "01_pf_thd_signatures.png", dpi=160)
    plt.close(fig)


def plot_waveforms():
    fig, axes = plt.subplots(1, 3, figsize=(14, 4.2), sharey=False)
    for ax, key in zip(axes, ["heater", "pc", "dryer"]):
        t, v, i = build_waveform([(2.0, key)], seed=3)
        sel = (t >= 2.0) & (t < 2.06)
        ax.plot((t[sel] - 2.0) * 1000, i[sel], color=DEVICES[key].color, lw=1.4)
        ax.set_title(f"{DEVICES[key].name} 电流波形（前 60ms）")
        ax.set_xlabel("时间（ms）")
        ax.set_ylabel("电流（A）")
        ax.grid(alpha=0.2)
    fig.tight_layout()
    fig.savefig(OUT / "02_current_waveforms.png", dpi=160)
    plt.close(fig)


def plot_vi_trajectory():
    fig, axes = plt.subplots(1, 3, figsize=(14, 4.4))
    for ax, key in zip(axes, ["heater", "pc", "dryer"]):
        t, v, i = build_waveform([(2.0, key)], seed=5)
        sel = (t >= 2.30) & (t < 2.34)
        ax.plot(v[sel], i[sel], color=DEVICES[key].color, lw=1.2)
        ax.set_title(f"{DEVICES[key].name} V-I 轨迹")
        ax.set_xlabel("电压 V")
        ax.set_ylabel("电流 A")
        ax.grid(alpha=0.2)
    fig.suptitle("V-I 轨迹：阻性负载接近直线，开关电源/电机形成明显回环", fontsize=11)
    fig.tight_layout()
    fig.savefig(OUT / "06_vi_trajectory.png", dpi=160)
    plt.close(fig)


def plot_scenarios(results):
    names = ["normal_multi", "heater", "mixed"]
    fig, axes = plt.subplots(len(names), 1, figsize=(13, 2.6 * len(names)), sharex=True)
    for ax, name in zip(axes, names):
        r = results[name]
        t, v, i = r["waveform"]
        # 100ms 窗口功率曲线
        step = int(FS * 0.1)
        p = []
        ts = []
        for a in range(0, len(t) - step, step):
            b = a + step
            p.append(float(np.mean(v[a:b] * i[a:b])))
            ts.append((t[a] + t[b]) / 2)
        ax.plot(ts, p, color="#1d4ed8", lw=1.2)
        for e in r["events"]:
            color = "#d94841" if e["signature"] in ("resistive", "motor") else "#2d9b6f"
            ax.axvline(e["start_s"], color=color, ls="--", lw=1)
            ax.annotate(e["device"], (e["start_s"], max(p) * 0.9),
                        rotation=90, fontsize=7, color=color, ha="right")
        ax.set_title(r["title"] + " · " + r["expect"], fontsize=10)
        ax.set_ylabel("总功率 W")
        ax.grid(alpha=0.2)
    axes[-1].set_xlabel("时间（s）")
    fig.tight_layout()
    fig.savefig(OUT / "03_scenario_power.png", dpi=160)
    plt.close(fig)


def plot_feature_scatter(results):
    fig, ax = plt.subplots(figsize=(8.2, 5.4))
    palette = {"resistive": "#d94841", "pc_pfc": "#2f6fed", "motor": "#b25c9e",
               "smps": "#8a63d2", "uncertain": "#7a8fa8", "mixed": "#e0a100"}
    for name, r in results.items():
        for e in r["events"]:
            f = e["features"]
            ax.scatter(f["thd"] * 100, f["pf"], s=70, c=palette.get(e["signature"], "#777"),
                       edgecolor="white", linewidth=0.8, zorder=3)
            ax.annotate(e["device"], (f["thd"] * 100, f["pf"]),
                        xytext=(4, 4), textcoords="offset points", fontsize=7)
    ax.axvline(6, color="#d94841", ls="--", lw=1, alpha=0.6)
    ax.axhline(0.985, color="#d94841", ls="--", lw=1, alpha=0.6)
    ax.set_xlabel("电流 THD（%）")
    ax.set_ylabel("PF")
    ax.set_title("事件特征分布：阻性区在左上角（高 PF、低 THD）")
    ax.grid(alpha=0.2)
    ax.set_xlim(0, 40)
    fig.tight_layout()
    fig.savefig(OUT / "04_feature_scatter.png", dpi=160)
    plt.close(fig)


def plot_decision_table(results):
    rows = []
    for name, r in results.items():
        for e in r["events"]:
            rows.append([r["title"], e["device"], e["signature"],
                         f'{e["features"]["step_w"]:.0f}W',
                         f'{e["features"]["pf"]:.3f}',
                         f'{e["features"]["thd"]*100:.1f}%',
                         e["baseline_rule"], e["signature_rule"]])
    headers = ["场景", "设备", "签名", "阶跃", "PF", "THD", "只看阶跃", "波形签名"]
    fig, ax = plt.subplots(figsize=(15, 0.45 * (len(rows) + 2)))
    ax.axis("off")
    table = ax.table(cellText=rows, colLabels=headers, loc="center", cellLoc="left")
    table.auto_set_font_size(False)
    table.set_fontsize(7.2)
    table.scale(1, 1.45)
    ax.set_title("规则对比：只看阶跃 vs 阶跃 + PF/THD/涌流", fontsize=12, pad=8)
    fig.tight_layout()
    fig.savefig(OUT / "05_decision_table.png", dpi=160)
    plt.close(fig)


def main():
    plot_device_signatures()
    plot_waveforms()
    results = {}
    for name, spec in SCENARIOS.items():
        results[name] = evaluate_scenario(name, spec)
    plot_scenarios(results)
    plot_vi_trajectory()
    plot_feature_scatter(results)
    plot_decision_table(results)

    socket_rows = evaluate_socket_demo()
    payload = {"socket_demo": socket_rows}
    for name, r in results.items():
        payload[name] = {
            "title": r["title"],
            "expect": r["expect"],
            "events": r["events"],
        }
    (OUT / "results.json").write_text(json.dumps(payload, ensure_ascii=False, indent=2), encoding="utf-8")

    print(json.dumps({
        name: [(e["device"], e["signature"], e["baseline_rule"], e["signature_rule"])
               for e in r["events"]]
        for name, r in results.items()
    }, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()
