export const dormStatusText = (status?: string) => {
  const map: Record<string, string> = {
    normal: '正常',
    warned: '提醒',
    cut_off: '分闸',
    locked: '锁定',
  }
  return map[status || ''] || '未知'
}

export const dormStatusLongText = (status?: string) => {
  const map: Record<string, string> = {
    normal: '用电正常',
    warned: '提醒中',
    cut_off: '已模拟分闸',
    locked: '已锁定',
  }
  return map[status || ''] || '加载中'
}

export const alertLevelText = (level?: string) =>
  level === 'urgent' ? '紧急' : level === 'warn' ? '提醒' : '提示'

/** 锁定剩余时间文案：用于管理大屏与学生端。 */
export const lockRemainingText = (lockUntil?: string | null) => {
  if (!lockUntil) return '等待管理员解锁'
  const end = new Date(lockUntil).getTime()
  if (Number.isNaN(end)) return '等待管理员解锁'
  const diff = end - Date.now()
  if (diff <= 0) return '即将自动解锁'
  const totalMinutes = Math.ceil(diff / 60000)
  const hours = Math.floor(totalMinutes / 60)
  const minutes = totalMinutes % 60
  return hours > 0 ? `${hours} 小时 ${minutes} 分后自动解锁` : `${minutes} 分钟后自动解锁`
}

/** 锁定时钟：21:15 这类短格式。 */
export const lockUntilClock = (lockUntil?: string | null) => {
  if (!lockUntil) return ''
  const date = new Date(lockUntil)
  if (Number.isNaN(date.getTime())) return ''
  return date.toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit', hour12: false })
}

export const alertStatusText = (status?: string) => {
  const map: Record<string, string> = {
    open: '待通知',
    notified: '待处理',
    student_responded: '处理中',
    reviewing: '复核中',
    resolved: '已处理',
    closed: '已关闭',
  }
  return map[status || ''] || status || ''
}

export const alertTypeText = (type?: string) => {
  const map: Record<string, string> = {
    resistive: '阻性',
    overload: '总功率',
    motor: '电机类',
    leakage: '漏电',
    temp: '温度',
    night_anomaly: '夜间异常',
  }
  return map[type || ''] || type || ''
}

export const notificationTypeText = (type?: string) => {
  const map: Record<string, string> = {
    alert: '告警',
    appeal: '申诉',
    learning: '学习',
    repair: '报修',
    briefing: '简报',
    system: '系统',
  }
  return map[type || ''] || '通知'
}

export const appealStatusText = (status?: string) => {
  const map: Record<string, string> = {
    submitted: '待复核',
    reviewing: '复核中',
    approved: '已通过',
    rejected: '已驳回',
    withdrawn: '已撤回',
  }
  return map[status || ''] || status || ''
}

export const appealReasonText = (reason?: string) => {
  const map: Record<string, string> = {
    misjudge: '误判',
    device_fault: '设备故障',
    special: '特殊情况',
  }
  return map[reason || ''] || reason || ''
}

/** 课程名：course_id 可能带卷别后缀（`L-RES-01:A`），统一去掉。 */
export const courseText = (courseId?: string) => {
  const id = (courseId || '').split(':')[0]
  const map: Record<string, string> = {
    'L-RES-01': '阻性负载识别',
    'L-PWR-01': '总功率与过载',
    'L-SAFE-01': '漏电与温度',
  }
  return map[id] || '安全用电'
}

export const repairStatusText = (status?: string) => {
  const map: Record<string, string> = {
    open: '待接单',
    accepted: '已接单',
    processing: '处理中',
    done: '待评价',
    closed: '已完成',
  }
  return map[status || ''] || '未知状态'
}

export const repairCategoryText = (category?: string) => {
  const map: Record<string, string> = {
    socket: '插座',
    trip: '跳闸',
    heat: '发热',
    other: '其他',
  }
  return map[category || ''] || '其他'
}

/** 问答来源：`rag` 有条款依据，`rule` 走规则，`fallback` 兜底，`none` 未命中。 */
/** 回答来源标签：同一来源在不同意图下含义不同（例如 rule 在能力自述里是「能力说明」）。 */
export const qaSourceText = (source?: string, intent?: string) => {
  if (intent === 'meta_capability') return '能力说明'
  if (intent === 'account_status') return '本宿舍状态'
  if (intent === 'oos') return '超出范围'
  if (intent === 'regulation_qa' && (source === 'rule' || source === 'none')) return '未找到依据'
  const map: Record<string, string> = {
    rag: '依据条款',
    rule: '规则回答',
    fallback: '兜底回答',
    commonsense: '常识回答',
    llm: '通用回答',
    chat: '通用回答',
    none: '未找到依据',
  }
  return map[source || ''] || '通用回答'
}

export const qaSourceClass = (source?: string, intent?: string) => {
  if (intent === 'regulation_qa' && (source === 'rule' || source === 'none')) return 'info'
  if (intent === 'oos') return 'info'
  if (source === 'fallback') return 'warn'
  if (source === 'rag' || source === 'rule' || source === 'commonsense') return 'ok'
  return 'info'
}

export const qaIntentText = (intent?: string) => {
  const map: Record<string, string> = {
    regulation: '规定问答',
    regulation_qa: '规定问答',
    account_status: '本宿舍状态',
    meta_capability: '能力说明',
    oos: '超出范围',
    general: '通用对话',
  }
  return map[intent || ''] || ''
}

/** 倒计时统一 mm:ss，left 为剩余秒数。 */
export const countdownText = (left?: number | null) => {
  if (left === null || left === undefined || Number.isNaN(left)) return '--:--'
  const safe = Math.max(0, Math.floor(left))
  const minutes = Math.floor(safe / 60)
  const seconds = safe % 60
  return `${String(minutes).padStart(2, '0')}:${String(seconds).padStart(2, '0')}`
}
