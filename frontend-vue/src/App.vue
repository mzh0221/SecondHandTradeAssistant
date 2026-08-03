<template>
  <div class="app-shell">
    <!-- 顶部导航栏：深绿底白字，风格致敬南林官网 -->
    <header class="site-header">
      <div class="container header-inner">
        <router-link to="/" class="brand">
          <!-- 站标徽章（取自 t_logo.png 左侧圆形徽章，替换原 SVG 校徽） -->
          <img
            class="brand-badge"
            src="/logo-badge.png"
            alt="校园二手交易智能助手"
            :title="badgeNote"
          />
          <div class="brand-text">
            <span class="site-name">校园二手交易智能助手</span>
            <span class="site-sub">绿色校园 · 闲置新生</span>
          </div>
        </router-link>

        <nav class="main-nav">
          <router-link to="/" class="nav-link" :class="{ active: isActive('/') }">首页</router-link>
          <router-link to="/publish" class="nav-link" :class="{ active: isActive('/publish') }">发布</router-link>
          <router-link to="/mine" class="nav-link" :class="{ active: isActive('/mine') }">我的</router-link>
          <router-link v-if="auth.isAdmin" to="/admin" class="nav-link admin-link" :class="{ active: isActive('/admin') }">
            平台管理
          </router-link>
          <PushNotification v-if="auth.isLoggedIn" class="nav-bell" />
          <template v-if="auth.isLoggedIn">
            <router-link to="/mine" class="user-chip" :title="auth.username">
              <span class="user-avatar">{{ auth.displayName.charAt(0) }}</span>
              <span class="user-name">{{ auth.displayName }}</span>
            </router-link>
            <a class="logout-btn" @click="onLogout">退出</a>
          </template>
          <router-link v-else to="/login" class="login-btn">登录 / 注册</router-link>
        </nav>
      </div>
    </header>

    <!-- 主内容区 -->
    <main class="site-main">
      <router-view />
    </main>

    <!-- 页脚：深绿版权区 -->
    <footer class="site-footer">
      <div class="container footer-inner">
        <div class="footer-col footer-about">
          <div class="footer-title">校园二手交易智能助手</div>
          <p class="footer-desc">
            面向校园的二手交易平台：智能提取商品信息、AI 辅助议价、长期记忆推送，让闲置资源在校园内绿色流转。
          </p>
        </div>
        <div class="footer-col">
          <div class="footer-title">快速链接</div>
          <ul class="footer-links">
            <li><router-link to="/">首页</router-link></li>
            <li><router-link to="/publish">发布商品</router-link></li>
            <li><router-link to="/mine">我的</router-link></li>
          </ul>
        </div>
        <div class="footer-col">
          <div class="footer-title">联系方式</div>
          <ul class="footer-links">
            <li>地址：南京市龙蟠路159号</li>
            <li>邮编：210037</li>
            <li>服务时间：周一至周五 9:00 - 17:00</li>
          </ul>
        </div>
      </div>
      <div class="footer-bottom">
        <div class="container">
          <span>Copyright © 2026 校园二手交易智能助手 项目组</span>
          <span class="footer-note">界面风格致敬南京林业大学官网 njfu.edu.cn，本平台为课程项目，非官方站点</span>
        </div>
      </div>
    </footer>
  </div>
</template>

<script>
import { ElMessage } from 'element-plus'
import PushNotification from './components/PushNotification.vue'
import { logout as apiLogout, getMe } from './api'
import auth from './store/auth'

export default {
  name: 'App',
  components: { PushNotification },
  data() {
    return {
      auth,
      badgeNote: '站标图标（t_logo.png）'
    }
  },
  created() {
    this.validateSession()
  },
  methods: {
    /** 启动时校验本地登录态：token 失效则清理并跳转登录页（401 由拦截器处理） */
    async validateSession() {
      if (!auth.isLoggedIn) return
      try {
        const user = await getMe()
        auth.setUser(user)
      } catch (e) {
        // 401 已由拦截器清理登录态并跳转；其余错误静默保留本地状态
      }
    },
    isActive(path) {
      if (path === '/') {
        return this.$route.path === '/'
      }
      return this.$route.path.startsWith(path)
    },
    async onLogout() {
      try {
        await apiLogout()
      } catch (e) {
        // 即便服务端登出失败，本地登录态也照常清除
      }
      auth.logout()
      ElMessage.success('已退出登录')
      this.$router.push('/')
    }
  }
}
</script>

<style scoped>
.app-shell {
  display: flex;
  flex-direction: column;
  min-height: 100vh;
}

/* ---------- 顶部导航 ---------- */
.site-header {
  background: linear-gradient(90deg, #006f4f 0%, #0a7d5c 60%, #308a70 100%);
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.18);
  position: sticky;
  top: 0;
  z-index: 100;
}

.header-inner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 72px;
}

.brand {
  display: flex;
  align-items: center;
  gap: 12px;
  color: #ffffff;
  text-decoration: none;
}

.brand:hover {
  text-decoration: none;
}

.brand-badge {
  width: 46px;
  height: 46px;
  flex-shrink: 0;
  border-radius: 50%;
  object-fit: contain;
}

.brand-text {
  display: flex;
  flex-direction: column;
  line-height: 1.25;
}

.site-name {
  font-size: 20px;
  font-weight: 700;
  letter-spacing: 1px;
  color: #ffffff;
}

.site-sub {
  font-size: 12px;
  color: #cfe6dc;
  letter-spacing: 2px;
}

.main-nav {
  display: flex;
  align-items: center;
  gap: 6px;
}

.nav-link {
  padding: 8px 18px;
  border-radius: 4px;
  color: #e8f2ee;
  font-size: 16px;
  transition: background-color 0.2s, color 0.2s;
}

.nav-link:hover {
  color: #ffffff;
  background-color: rgba(255, 255, 255, 0.14);
  text-decoration: none;
}

.nav-link.active {
  color: #ffffff;
  background-color: rgba(255, 255, 255, 0.22);
  font-weight: 700;
}

.nav-bell {
  margin-left: 10px;
}

/* 管理员导航链接：橙色描边区分 */
.admin-link {
  border: 1px solid rgba(230, 144, 30, 0.75);
  border-radius: 999px;
  margin-left: 10px;
  padding: 5px 14px !important;
}
.admin-link:hover {
  border-color: #e6901e;
  background: rgba(230, 144, 30, 0.18) !important;
}
.admin-link.active {
  color: #e6901e !important;
}

/* ---------- 用户区 ---------- */
.user-chip {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  margin-left: 10px;
  padding: 5px 14px 5px 6px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.16);
  color: #ffffff;
  transition: background-color 0.2s;
}
.user-chip:hover {
  background: rgba(255, 255, 255, 0.28);
  text-decoration: none;
  color: #ffffff;
}
.user-avatar {
  width: 26px;
  height: 26px;
  border-radius: 50%;
  background: #e6901e;
  color: #fff;
  font-size: 14px;
  font-weight: 700;
  display: inline-flex;
  align-items: center;
  justify-content: center;
}
.user-name {
  font-size: 14px;
  max-width: 90px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.logout-btn {
  margin-left: 6px;
  padding: 6px 10px;
  border-radius: 4px;
  color: #d8ebe4;
  font-size: 14px;
  cursor: pointer;
  transition: color 0.2s, background-color 0.2s;
}
.logout-btn:hover {
  color: #ffffff;
  background: rgba(255, 255, 255, 0.14);
}
.login-btn {
  margin-left: 12px;
  padding: 8px 18px;
  border: 1px solid rgba(255, 255, 255, 0.6);
  border-radius: 999px;
  color: #ffffff;
  font-size: 14px;
  transition: all 0.2s;
}
.login-btn:hover {
  background: #ffffff;
  color: #006f4f;
  text-decoration: none;
}

/* ---------- 主内容 ---------- */
.site-main {
  flex: 1;
}

/* ---------- 页脚 ---------- */
.site-footer {
  background: #004d39;
  color: #d5e5de;
  margin-top: 40px;
}

.footer-inner {
  display: flex;
  flex-wrap: wrap;
  gap: 40px;
  padding-top: 36px;
  padding-bottom: 28px;
}

.footer-col {
  flex: 1;
  min-width: 220px;
}

.footer-title {
  color: #ffffff;
  font-size: 16px;
  font-weight: 700;
  margin-bottom: 14px;
  position: relative;
  padding-left: 12px;
}

.footer-title::before {
  content: "";
  position: absolute;
  left: 0;
  top: 4px;
  width: 4px;
  height: 16px;
  background: #e6901e;
  border-radius: 2px;
}

.footer-desc {
  font-size: 13px;
  color: #bcd8cd;
  line-height: 1.8;
  margin: 0;
}

.footer-links {
  list-style: none;
  margin: 0;
  padding: 0;
  font-size: 13px;
}

.footer-links li {
  margin-bottom: 10px;
  color: #cfe0d8;
}

.footer-links a {
  color: #cfe0d8;
}

.footer-links a:hover {
  color: #ffffff;
  text-decoration: underline;
}

.footer-bottom {
  border-top: 1px solid rgba(255, 255, 255, 0.12);
  padding: 14px 0;
  font-size: 12px;
  color: #9fc4b6;
  display: flex;
}

.footer-bottom .container {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  gap: 8px;
}

.footer-note {
  color: #8cb8a8;
}
</style>
