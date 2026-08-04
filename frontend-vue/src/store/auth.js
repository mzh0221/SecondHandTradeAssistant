/**
 * 用户登录状态管理（轻量全局状态，无额外依赖）
 * - token / user 持久化到 sessionStorage（按标签页隔离），刷新页面不丢失
 * - 说明：曾用 localStorage，但同一浏览器多标签页登录不同账号时会互相覆盖 token，
 *   导致刷新后身份错乱（表现为"聊天框没了/操作变成别的账号"）；
 *   改 sessionStorage 后每个标签页独立持有自己的登录态，多账号可同时测试。
 * - 提供 login / logout / setUser 与 userId、displayName 等便捷访问
 */
import { reactive } from 'vue'

const TOKEN_KEY = 'trade_token'
const USER_KEY = 'trade_user'

/** 从存储恢复登录态：优先 sessionStorage（标签页隔离），兼容旧 localStorage 数据 */
function readStored() {
  try {
    let token = sessionStorage.getItem(TOKEN_KEY)
    let user = JSON.parse(sessionStorage.getItem(USER_KEY) || 'null')
    // 旧版本数据在 localStorage：迁移到 sessionStorage 后清空，避免多标签页互相覆盖
    if (token == null && localStorage.getItem(TOKEN_KEY)) {
      token = localStorage.getItem(TOKEN_KEY)
      user = JSON.parse(localStorage.getItem(USER_KEY) || 'null')
      sessionStorage.setItem(TOKEN_KEY, token)
      sessionStorage.setItem(USER_KEY, JSON.stringify(user))
      localStorage.removeItem(TOKEN_KEY)
      localStorage.removeItem(USER_KEY)
    }
    return { token, user }
  } catch (e) {
    return { token: null, user: null }
  }
}

const stored = readStored()

const state = reactive({
  token: stored.token,
  user: stored.user
})

export const auth = {
  state,

  /** 是否已登录 */
  get isLoggedIn() {
    return !!state.token && !!state.user
  },

  /** 是否为管理员（role=ADMIN） */
  get isAdmin() {
    return !!state.user && state.user.role === 'ADMIN'
  },

  /** 当前用户 ID（未登录为 null） */
  get userId() {
    return state.user ? state.user.id : null
  },

  get username() {
    return state.user ? state.user.username : ''
  },

  /** 昵称/展示名 */
  get displayName() {
    return state.user ? state.user.name : ''
  },

  /** 登录成功后写入状态并持久化（sessionStorage 按标签页隔离） */
  setLogin(token, user) {
    state.token = token
    state.user = user
    sessionStorage.setItem(TOKEN_KEY, token)
    sessionStorage.setItem(USER_KEY, JSON.stringify(user))
    // 清掉旧 localStorage 数据，防止与其他标签页的旧 token 混淆
    localStorage.removeItem(TOKEN_KEY)
    localStorage.removeItem(USER_KEY)
  },

  /** 仅更新用户信息（如 /me 刷新） */
  setUser(user) {
    state.user = user
    sessionStorage.setItem(USER_KEY, JSON.stringify(user))
  },

  /** 退出登录，清空状态与本地存储 */
  logout() {
    state.token = null
    state.user = null
    sessionStorage.removeItem(TOKEN_KEY)
    sessionStorage.removeItem(USER_KEY)
    localStorage.removeItem(TOKEN_KEY)
    localStorage.removeItem(USER_KEY)
  }
}

/** 供 axios 请求拦截器使用：Authorization: Bearer {token} */
export function authHeader() {
  return auth.state.token ? { Authorization: `Bearer ${auth.state.token}` } : {}
}

export default auth
