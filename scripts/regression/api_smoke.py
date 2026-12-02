import httpx
import time

import os
B = os.getenv("ANSU_API", "http://127.0.0.1:8080")
c = httpx.Client(timeout=60)


def tok(username):
    body = {"username": username, "password": os.getenv("ANSU_PASSWORD", "Ansu@2026")}
    return c.post(B + "/api/auth/login", json=body).json()["data"]["token"]


stu = tok("student314")
mgr = tok("manager01")
adm = tok("admin01")
rep = tok("repair01")
cou = tok("counselor01")

cases = [
    ("health", None, "/api/health", "GET"),
    ("student.overview", stu, "/api/student/overview", "GET"),
    ("student.repairs", stu, "/api/student/repairs", "GET"),
    ("student.alerts", stu, "/api/student/alerts?limit=4", "GET"),
    ("student.energy", stu, "/api/student/energy/summary", "GET"),
    ("student.appeals", stu, "/api/student/appeals", "GET"),
    ("student.learning", stu, "/api/student/learning/task?alert_id=" + os.getenv("ALERT_ID", "112"), "GET"),
    ("student.records", stu, "/api/student/learning/records", "GET"),
    ("notifications", stu, "/api/notifications?limit=20", "GET"),
    ("qa", stu, "/api/qa", "POST", {"question": "跳闸了怎么办？"}),
    ("dashboard", mgr, "/api/dashboard/summary", "GET"),
    ("alerts", mgr, "/api/alerts?limit=5", "GET"),
    ("manager.repairs", mgr, "/api/manager/repairs", "GET"),
    ("manager.stats", mgr, "/api/manager/repairs/stats", "GET"),
    ("manager.appeals", mgr, "/api/manager/appeals", "GET"),
    ("briefings", mgr, "/api/admin/briefings?date=2026-11-29&type=daily", "GET"),
    ("analytics", adm, "/api/admin/analytics/overview?days=7", "GET"),
    ("provenance", adm, "/api/admin/provenance", "GET"),
    ("quizzes", adm, "/api/admin/quizzes", "GET"),
    ("regulations", adm, "/api/admin/regulations", "GET"),
    ("reg.search", adm, "/api/admin/regulations/search?q=%E8%B7%B3%E9%97%B8", "GET"),
    ("repair.tickets", rep, "/api/repair/tickets", "GET"),
    ("counselor", cou, "/api/counselor/overview", "GET"),
    ("ai.health", None, os.getenv("ANSU_AI", "http://127.0.0.1:8000") + "/ai/health", "GET", None, {"X-Internal-Token": "dev-internal-token"}),
]

rows = []
for case in cases:
    name, token, path, method = case[:4]
    body = case[4] if len(case) > 4 else None
    extra = case[5] if len(case) > 5 else {}
    headers = dict({"Authorization": "Bearer " + token} if token else {})
    headers.update(extra)
    url = path if path.startswith("http") else B + path
    started = time.time()
    try:
        r = c.request(method, url, headers=headers, json=body)
        ms = int((time.time() - started) * 1000)
        ok = r.status_code == 200
        if ok and r.headers.get("content-type", "").startswith("application/json"):
            ok = r.json().get("code") in (0, None)
        rows.append((name, r.status_code, ms, len(r.content), ok))
    except Exception as exc:
        rows.append((name, "ERR", int((time.time() - started) * 1000), 0, False, str(exc)[:80]))

for row in rows:
    print(row)
