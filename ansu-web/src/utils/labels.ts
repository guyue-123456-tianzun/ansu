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
