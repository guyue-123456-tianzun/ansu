"""回归前置：切场景、注入一次违规、等分闸、造一条申诉与报修，输出 alert id。

用法：
  python scripts/regression/prepare_fixture.py
  ALERT_ID=113 node scripts/regression/smoke.mjs
"""
import json
import os
import time

import httpx

BASE = os.getenv("ANSU_API", "http://127.0.0.1:8080")
client = httpx.Client(timeout=60)


def login(role, dorm=None):
    body = {"role": role}
    if dorm:
        body["dormId"] = dorm
    return client.post(BASE + "/api/auth/demo", json=body).json()["data"]["token"]


admin = login("admin")
student = login("student", 314)
headers = lambda token: {"Authorization": "Bearer " + token}

client.post(BASE + "/api/demo/switch", headers=headers(admin), json={"scene": "violation"})
client.post(BASE + "/api/demo/inject", headers=headers(admin), json={
    "dormId": 314, "device": "kettle_800", "durationS": 8, "scene": "violation",
})

alert_id = None
for _ in range(24):
    time.sleep(0.5)
    overview = client.get(BASE + "/api/student/overview", headers=headers(student)).json()["data"]
    if overview.get("active_alert"):
        alert_id = overview["active_alert"]["id"]
        break
if not alert_id:
    raise SystemExit("未产生告警，检查后端与 demo 场景")

for _ in range(20):
    time.sleep(0.5)
    overview = client.get(BASE + "/api/student/overview", headers=headers(student)).json()["data"]
    if overview["dorm"]["status"] == "cut_off":
        break

appeal = client.post(BASE + "/api/student/appeals", headers=headers(student), json={
    "alertId": alert_id, "reasonType": "misjudge", "statement": "回归前置：设备已撤除",
}).json().get("data") or {}
repair = client.post(BASE + "/api/student/repairs", headers=headers(student), json={
    "category": "socket", "description": "回归前置：插座松动需要检查",
}).json().get("data") or {}

print(json.dumps({
    "alert": alert_id,
    "appeal": appeal.get("appeal_id"),
    "repair": repair.get("id"),
    "repair_status": repair.get("status"),
}, ensure_ascii=False))
