<template>
  <el-popover
    v-model:visible="visible"
    placement="bottom-end"
    :width="340"
    trigger="click"
    popper-class="push-popper"
  >
    <template #reference>
      <div class="bell-wrap" @click="fetchNotifications">
        <el-badge :value="unread" :hidden="unread === 0" :max="99" class="bell-badge">
          <el-icon :size="22" class="bell-icon"><Bell /></el-icon>
        </el-badge>
      </div>
    </template>

    <div class="push-panel">
      <div class="push-head">
        <span class="push-title">推送消息</span>
        <span class="push-unread" v-if="unread > 0">未读 {{ unread }} 条</span>
        <span class="push-unread push-none" v-else>暂无未读</span>
      </div>
      <div class="push-list" v-loading="loading">
        <div v-if="notifications.length === 0 && !loading" class="push-empty">
          暂时没有新的推送消息
        </div>
        <div
          v-for="n in notifications"
          :key="n.id"
          class="push-item"
          :class="{ 'is-unread': !n.read }"
          @click="goDetail(n.itemId)"
        >
          <span class="push-dot" v-if="!n.read"></span>
          <div class="push-body">
            <p class="push-content">{{ n.content }}</p>
            <span class="push-time">{{ formatTime(n.createdAt) }}</span>
          </div>
        </div>
      </div>
    </div>
  </el-popover>
</template>

<script>
import { getNotifications } from '../api'
import { Bell } from '@element-plus/icons-vue'
import auth from '../store/auth'
import { formatTime } from '../utils/format'

const POLL_INTERVAL = 30000 // 30 秒轮询一次

export default {
  name: 'PushNotification',
  components: { Bell },
  data() {
    return {
      visible: false,
      loading: false,
      notifications: [],
      unread: 0,
      timer: null
    }
  },
  mounted() {
    this.fetchNotifications()
    this.timer = setInterval(this.fetchNotifications, POLL_INTERVAL)
  },
  beforeUnmount() {
    if (this.timer) clearInterval(this.timer)
  },
  methods: {
    async fetchNotifications() {
      // 仅在登录态下轮询（组件由 App.vue 按登录态控制渲染）
      if (!auth.userId) return
      try {
        // silent：轮询失败静默降级，不弹全局错误提示
        const data = await getNotifications(auth.userId, { silent: true })
        this.notifications = (data && data.list) || []
        this.unread = (data && data.unread) || 0
      } catch (e) {
        // 后端未启动时静默降级，避免轮询刷屏
      }
    },
    goDetail(itemId) {
      if (!itemId) return
      this.visible = false
      this.$router.push(`/detail/${itemId}`)
    },
    formatTime
  }
}
</script>

<style scoped>
.bell-wrap {
  cursor: pointer;
  display: flex;
  align-items: center;
  padding: 6px;
  border-radius: 4px;
  transition: background-color 0.2s;
}

.bell-wrap:hover {
  background-color: rgba(255, 255, 255, 0.16);
}

.bell-icon {
  color: #ffffff;
}

.push-panel {
  font-size: 13px;
}

.push-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-bottom: 10px;
  border-bottom: 1px solid #eef0e6;
  margin-bottom: 6px;
}

.push-title {
  font-size: 15px;
  font-weight: 700;
  color: #333333;
}

.push-unread {
  color: #e6901e;
  font-size: 12px;
}

.push-none {
  color: #999999;
}

.push-list {
  max-height: 320px;
  overflow-y: auto;
}

.push-empty {
  text-align: center;
  color: #999999;
  padding: 30px 0;
}

.push-item {
  display: flex;
  gap: 8px;
  padding: 10px 6px;
  border-radius: 4px;
  cursor: pointer;
  border-bottom: 1px solid #f2f3ec;
}

.push-item:hover {
  background-color: #f7f9f3;
}

.push-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: #e6901e;
  flex-shrink: 0;
  margin-top: 6px;
}

.push-body {
  flex: 1;
  min-width: 0;
}

.push-content {
  margin: 0 0 4px;
  color: #333333;
  line-height: 1.5;
}

.push-time {
  color: #999999;
  font-size: 12px;
}
</style>
