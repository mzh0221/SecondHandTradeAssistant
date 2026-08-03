<template>
  <div class="login-page">
    <!-- 左侧品牌区 -->
    <div class="login-brand">
      <img class="brand-badge" src="/logo-badge.png" alt="站标" />
      <h1 class="brand-name">校园二手交易智能助手</h1>
      <p class="brand-slogan">绿色校园 · 闲置新生</p>
      <p class="brand-desc">搜索、议价、成交，让每一件闲置都找到新主人。</p>
    </div>

    <!-- 右侧表单卡片 -->
    <div class="login-card">
      <el-tabs v-model="mode" class="login-tabs" stretch>
        <el-tab-pane label="登录" name="login" />
        <el-tab-pane label="注册" name="register" />
      </el-tabs>

      <el-form
        ref="formRef"
        :model="form"
        :rules="mode === 'login' ? loginRules : registerRules"
        label-position="top"
        size="large"
        @submit.prevent="onSubmit"
      >
        <el-form-item label="用户名" prop="username">
          <el-input v-model="form.username" placeholder="请输入用户名" clearable />
        </el-form-item>

        <el-form-item v-if="mode === 'register'" label="昵称" prop="name">
          <el-input v-model="form.name" placeholder="请输入昵称（可空，默认取用户名）" clearable />
        </el-form-item>

        <el-form-item label="密码" prop="password">
          <el-input
            v-model="form.password"
            type="password"
            placeholder="请输入密码"
            show-password
          />
        </el-form-item>

        <el-form-item>
          <el-button type="primary" class="submit-btn" :loading="loading" @click="onSubmit">
            {{ mode === 'login' ? '登 录' : '注 册' }}
          </el-button>
        </el-form-item>
      </el-form>

      <div v-if="mode === 'login'" class="login-tip">
        演示账号：<code>user1</code> / <code>123456</code>（管理员 <code>admin</code> / <code>123456</code>）
      </div>
      <div v-else class="login-tip">注册成功后自动登录</div>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { login as apiLogin, register as apiRegister } from '../api'
import auth from '../store/auth'

const router = useRouter()
const route = useRoute()

const mode = ref('login')
const loading = ref(false)
const formRef = ref(null)

const form = reactive({
  username: '',
  name: '',
  password: ''
})

const usernameRule = [
  { required: true, message: '请输入用户名', trigger: 'blur' },
  { pattern: /^[A-Za-z0-9_]{3,20}$/, message: '3~20 位字母、数字或下划线', trigger: 'blur' }
]
const passwordRule = [
  { required: true, message: '请输入密码', trigger: 'blur' },
  { min: 6, max: 32, message: '密码长度 6~32 位', trigger: 'blur' }
]
const loginRules = {
  username: usernameRule,
  password: passwordRule
}
const registerRules = {
  username: usernameRule,
  password: passwordRule,
  name: [{ max: 20, message: '昵称不超过 20 字', trigger: 'blur' }]
}

async function onSubmit() {
  // 防重复提交：Enter 触发表单 submit 与按钮点击可能同时触发
  if (loading.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  loading.value = true
  try {
    const data = mode.value === 'login'
      ? await apiLogin({ username: form.username, password: form.password })
      : await apiRegister({ username: form.username, name: form.name, password: form.password })
    auth.setLogin(data.token, data.user)
    ElMessage.success(mode.value === 'login' ? '登录成功' : '注册成功，已自动登录')
    const redirect = route.query.redirect
    router.replace(redirect && redirect.startsWith('/') ? redirect : '/mine')
  } catch (e) {
    // 错误提示已由 axios 拦截器统一弹出
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-page {
  min-height: calc(100vh - 120px);
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 72px;
  padding: 48px 24px;
  background:
    radial-gradient(ellipse at 15% 10%, rgba(48, 138, 112, 0.18), transparent 55%),
    radial-gradient(ellipse at 85% 90%, rgba(230, 144, 30, 0.12), transparent 50%),
    var(--njfu-bg, #f5f6f0);
}

.login-brand {
  max-width: 380px;
  text-align: center;
}
.brand-badge {
  width: 96px;
  height: 96px;
  border-radius: 50%;
  object-fit: contain;
}
.brand-name {
  margin: 18px 0 8px;
  font-size: 30px;
  font-weight: 700;
  color: var(--njfu-primary, #006f4f);
  letter-spacing: 2px;
}
.brand-slogan {
  margin: 0 0 14px;
  font-size: 16px;
  color: var(--njfu-accent, #e6901e);
  letter-spacing: 6px;
}
.brand-desc {
  margin: 0;
  color: #666;
  line-height: 1.8;
}

.login-card {
  width: 400px;
  padding: 32px 36px 28px;
  background: #fff;
  border-radius: 12px;
  box-shadow: 0 12px 40px rgba(0, 111, 79, 0.12);
}
.login-tabs :deep(.el-tabs__item.is-active) {
  color: var(--njfu-primary, #006f4f);
}
.login-tabs :deep(.el-tabs__active-bar) {
  background: var(--njfu-primary, #006f4f);
}
.submit-btn {
  width: 100%;
  margin-top: 4px;
}
.login-tip {
  margin-top: 6px;
  text-align: center;
  font-size: 13px;
  color: #999;
}
.login-tip code {
  color: var(--njfu-primary, #006f4f);
  background: rgba(0, 111, 79, 0.08);
  padding: 2px 6px;
  border-radius: 4px;
}

@media (max-width: 860px) {
  .login-page { flex-direction: column; gap: 28px; }
  .login-card { width: 100%; max-width: 400px; }
}
</style>
