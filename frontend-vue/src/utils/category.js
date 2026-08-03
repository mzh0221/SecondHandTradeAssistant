/**
 * 商品类别常量与展示映射（各页面共用，避免重复定义）
 */

/** 可选类别（发布页下拉选项） */
export const CATEGORIES = ['数码电子', '教材书籍', '生活用品', '运动户外', '服饰箱包']

/** 首页筛选的“全部”标签（不作为真实类别下发） */
export const ALL_CATEGORY = '全部'

/** 类别 -> Element Plus 图标名（全局已注册图标） */
export const ICON_MAP = {
  '数码电子': 'Cpu',
  '教材书籍': 'Reading',
  '生活用品': 'House',
  '运动户外': 'Basketball',
  '服饰箱包': 'Suitcase'
}

/** 类别 -> 卡片/横幅渐变色 */
export const GRADIENT_MAP = {
  '数码电子': 'linear-gradient(135deg, #006f4f 0%, #308a70 100%)',
  '教材书籍': 'linear-gradient(135deg, #009dab 0%, #6fc3c8 100%)',
  '生活用品': 'linear-gradient(135deg, #308a70 0%, #8cbbae 100%)',
  '运动户外': 'linear-gradient(135deg, #e6901e 0%, #f2b25c 100%)',
  '服饰箱包': 'linear-gradient(135deg, #4f7a6b 0%, #8cbbae 100%)'
}

/** 未知类别的兜底渐变色 */
export const DEFAULT_GRADIENT = 'linear-gradient(135deg, #006f4f 0%, #009dab 100%)'

/** 类别 -> 图标（未知类别回退 Goods） */
export function iconOf(category) {
  return ICON_MAP[category] || 'Goods'
}

/** 类别 -> 渐变色（未知类别回退默认色） */
export function gradientOf(category) {
  return GRADIENT_MAP[category] || DEFAULT_GRADIENT
}
