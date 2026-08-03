/**
 * 通用格式化工具：价格 / 时间（各页面共用，避免重复实现）
 */

/** 价格格式化：保留两位小数（null/非法值回退 0.00） */
export function priceText(v) {
  if (v === null || v === undefined || v === '') return '0.00'
  const n = Number(v)
  return Number.isNaN(n) ? '0.00' : n.toFixed(2)
}

/** 日期时间格式化：默认到分钟（yyyy-MM-dd HH:mm），列表卡片可只取日期 */
export function formatTime(str, withTime = true) {
  if (!str) return ''
  return String(str).slice(0, withTime ? 16 : 10)
}

/** 日期格式化（仅 yyyy-MM-dd） */
export function formatDate(str) {
  return formatTime(str, false)
}
