/**
 * 用户登录状态管理（轻量全局状态，无额外依赖）
 * - token / user 持久化到 localStorage，刷新页面不丢失
 * - 提供 login / logout / setUser 与 userId、displayName 等便捷访问
 */
import { reactive } from 'vue'

const TOKEN_KEY = 'trade_token'
const USER_KEY = 'trade_user'

/** 从 localStorage 恢复登录态 */
function readStored() {
  try {
    const token = localStorage.getItem(TOKEN_KEY)
    const user = JSON.parse(localStorage.getItem(USER_KEY) || 'null')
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

  /** 登录成功后写入状态并持久化 */
  setLogin(token, user) {
    state.token = token
    state.user = user
    localStorage.setItem(TOKEN_KEY, token)
    localStorage.setItem(USER_KEY, JSON.stringify(user))
  },

  /** 仅更新用户信息（如 /me 刷新） */
  setUser(user) {
    state.user = user
    localStorage.setItem(USER_KEY, JSON.stringify(user))
  },

  /** 退出登录，清空状态与本地存储 */
  logout() {
    state.token = null
    state.user = null
    localStorage.removeItem(TOKEN_KEY)
    localStorage.removeItem(USER_KEY)
  }
}

/** 供 axios 请求拦截器使用：Authorization: Bearer {token} */
export function authHeader() {
  return auth.state.token ? { Authorization: `Bearer ${auth.state.token}` } : {}
}

export default auth
