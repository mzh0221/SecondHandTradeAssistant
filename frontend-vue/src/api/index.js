/**
 * 校园二手交易智能助手 - API 封装
 * 对齐 docs/API.md：
 *   - Java 后端 http://localhost:8080/api（dev 下由 vue.config.js 代理 /api）
 *   - Python AI 服务 http://localhost:8000（dev 下由 vue.config.js 代理 /ai）
 * Java 后端统一返回 { code: 0, message, data }，code=0 表示成功。
 */
import axios from 'axios'
import { ElMessage } from 'element-plus'
import { authHeader, auth } from '../store/auth'
import router from '../router'

const request = axios.create({
  baseURL: '/api',
  timeout: 15000
})

// HTTP 状态码 -> 中文提示（兜底，业务 message 优先）
const STATUS_TEXT = {
  400: '请求参数有误，请检查后重试',
  401: '登录已过期，请重新登录',
  403: '没有权限执行该操作',
  404: '请求的资源不存在',
  409: '操作冲突，请稍后重试',
  500: '服务器繁忙，请稍后重试'
}

/** 统一错误提示：silent 配置（轮询等场景）由调用方自行处理，不弹全局提示 */
function toastError(error) {
  if (error && error.config && error.config.silent) return
  const status = error && error.response && error.response.status
  const detail = (error.response && error.response.data &&
    (error.response.data.message || error.response.data.detail)) || null
  ElMessage.error(detail || STATUS_TEXT[status] || (error && error.message) || '网络异常，请稍后重试')
}

/** 401 统一处理：清理本地登录态并跳转登录页（登录页自身与 silent 场景除外） */
function handleUnauthorized(error) {
  if (!error || !error.response || error.response.status !== 401) return
  auth.logout()
  if (!error.config || !error.config.silent) {
    if (router.currentRoute.value.name !== 'login') {
      router.push({ name: 'login', query: { redirect: router.currentRoute.value.fullPath } })
    }
  }
}

/** 响应拦截器（Java 后端统一返回 { code, message, data }） */
function responseHandler(response) {
  const res = response.data
  if (res && typeof res === 'object' && 'code' in res) {
    if (res.code === 0) return res.data
    const err = new Error(res.message || '请求失败')
    err.config = response.config
    toastError(err)
    return Promise.reject(err)
  }
  return res
}

function errorHandler(error) {
  handleUnauthorized(error)
  toastError(error)
  return Promise.reject(error)
}

// 请求拦截器：登录态下自动携带 Authorization: Bearer {token}
request.interceptors.request.use(
  (config) => {
    Object.assign(config.headers, authHeader())
    return config
  },
  (error) => Promise.reject(error)
)

request.interceptors.response.use(responseHandler, errorHandler)

const aiRequest = axios.create({
  baseURL: '/ai',
  timeout: 15000
})

aiRequest.interceptors.request.use(
  (config) => {
    Object.assign(config.headers, authHeader())
    return config
  },
  (error) => Promise.reject(error)
)

aiRequest.interceptors.response.use(responseHandler, errorHandler)

/* ---------------- 商品 Item ---------------- */

// 1.1 商品列表（搜索 + 筛选 + 排序 + 分页）
export function getItems(params) {
  return request.get('/items', { params })
}

// 1.2 商品详情（含价格评估 evaluation）
export function getItem(id) {
  return request.get(`/items/${id}`)
}

// 1.3 发布商品（description 非空时后端自动提取）
export function createItem(data) {
  return request.post('/items', data)
}

// 1.4 智能提取（发布页“智能提取”按钮）
export function extractItem(text) {
  return request.post('/items/extract', { text })
}

/* ---------------- 议价 Bargain ---------------- */

// 2.1 发起议价（买家身份取登录用户，无需传 buyerId）
export function createBargainSession(data) {
  return request.post('/bargain/sessions', data)
}

// 2.2 查询会话（含消息列表）
export function getBargainSession(sessionId) {
  return request.get(`/bargain/sessions/${sessionId}`)
}

// 2.3 买家出价
export function offerPrice(sessionId, data) {
  return request.post(`/bargain/sessions/${sessionId}/offer`, data)
}

// 2.4 卖家还价
export function counterPrice(sessionId, data) {
  return request.post(`/bargain/sessions/${sessionId}/counter`, data)
}

// 2.5 买家接受（成交确认）
export function acceptBargain(sessionId, data) {
  return request.post(`/bargain/sessions/${sessionId}/accept`, data)
}

// 2.6 拒绝（结束议价）：身份由后端按登录用户自动判定，只需传 content
export function rejectBargain(sessionId, data) {
  return request.post(`/bargain/sessions/${sessionId}/reject`, data)
}

// 2.7 AI 议价话术：说话方由后端自动判定，只需传 context
export function aiReply(sessionId, data) {
  return request.post(`/bargain/sessions/${sessionId}/ai-reply`, data)
}

// 2.8 重新议价：删除该商品上与当前用户相关的旧会话，回到"未议价"状态
export function resetBargainSession(data) {
  return request.post('/bargain/sessions/reset', data)
}

/* ---------------- 认证 Auth ---------------- */

// 注册（成功自动登录，返回 { token, user }）
export function register(data) {
  return request.post('/auth/register', data)
}

// 登录（返回 { token, user }）
export function login(data) {
  return request.post('/auth/login', data)
}

// 当前用户（按请求头 token 换取用户信息）
export function getMe() {
  return request.get('/auth/me')
}

// 登出（销毁服务端 token）
export function logout() {
  return request.post('/auth/logout')
}

/* ---------------- 管理端 Admin（仅管理员，请求头携带 token） ---------------- */

// 平台统计
export function getAdminStats() {
  return request.get('/admin/stats')
}

// 全部商品（含已售/下架）
export function getAdminItems() {
  return request.get('/admin/items')
}

// 商品上下架/标记已售
export function setAdminItemStatus(id, status) {
  return request.put(`/admin/items/${id}/status`, { status })
}

// 全部用户
export function getAdminUsers() {
  return request.get('/admin/users')
}

// 设置用户角色
export function setAdminUserRole(id, role) {
  return request.put(`/admin/users/${id}/role`, { role })
}

// 删除用户
export function deleteAdminUser(id) {
  return request.delete(`/admin/users/${id}`)
}

/* ---------------- 用户行为（userId 取自登录用户） ---------------- */

// 3.1 收藏 / 取消收藏（再次调用即取消）
export function toggleFavorite(userId, itemId) {
  return request.post(`/users/${userId}/favorites`, { itemId })
}

// 3.2 收藏列表
export function getFavorites(userId) {
  return request.get(`/users/${userId}/favorites`)
}

// 3.3 记录浏览
export function recordBrowse(userId, itemId) {
  return request.post(`/users/${userId}/browse`, { itemId })
}

// 3.4 浏览记录
export function getBrowseHistory(userId) {
  return request.get(`/users/${userId}/browse`)
}

// 3.5 主动推送（长期记忆推荐）
export function getRecommendations(userId, config = {}) {
  return request.get(`/users/${userId}/recommendations`, config)
}

// 3.6 推送消息（红点）
export function getNotifications(userId, config = {}) {
  return request.get(`/users/${userId}/notifications`, config)
}

// 3.7 我发布的商品（含已售/下架）
export function getPublished(userId) {
  return request.get(`/users/${userId}/published`)
}

// 3.8 我购买的商品（议价成交）
export function getPurchased(userId) {
  return request.get(`/users/${userId}/purchased`)
}

/* ---------------- 站内信 Message ---------------- */

// 发送私信（{ receiverId, content, itemId? }）
export function sendMessage(data) {
  return request.post('/messages', data)
}

// 会话列表
export function getConversations(config = {}) {
  return request.get('/messages/conversations', config)
}

// 与某人的混合聊天（私信+议价）：itemId 可选，来自详情页"联系卖家"，返回 { messages, bargain }
export function getMessages(otherId, itemId) {
  return request.get(`/messages/with/${otherId}`, { params: { itemId } })
}

// 未读总数（导航栏红点）
export function getUnreadCount(config = {}) {
  return request.get('/messages/unread-count', config)
}

/* ---------------- Python AI 服务（FastAPI :8000） ---------------- */

// 4.1 健康检查
export function aiHealth() {
  return aiRequest.get('/health')
}

// 4.2 描述润色
export function polishText(text) {
  return aiRequest.post('/polish', { text })
}

// 4.3 议价话术生成
export function generateReply(data) {
  return aiRequest.post('/generate', data)
}

export default {
  getItems,
  getItem,
  createItem,
  extractItem,
  register,
  login,
  getMe,
  logout,
  getAdminStats,
  getAdminItems,
  setAdminItemStatus,
  getAdminUsers,
  setAdminUserRole,
  deleteAdminUser,
  createBargainSession,
  getBargainSession,
  offerPrice,
  counterPrice,
  acceptBargain,
  rejectBargain,
  aiReply,
  toggleFavorite,
  getFavorites,
  recordBrowse,
  getBrowseHistory,
  getRecommendations,
  getNotifications,
  getPublished,
  getPurchased,
  sendMessage,
  getConversations,
  getMessages,
  getUnreadCount,
  aiHealth,
  polishText,
  generateReply
}
