<template>
  <div class="admin-page">
    <!-- 页头 -->
    <div class="page-header">
      <span class="header-bar" />
      <h2 class="header-title">平台管理</h2>
      <span class="header-tip">管理员专属 · {{ auth.displayName }}</span>
    </div>

    <!-- 统计卡片 -->
    <el-row :gutter="16" class="stat-row">
      <el-col :xs="12" :sm="8" :md="4" v-for="s in statCards" :key="s.label">
        <div class="stat-card">
          <div class="stat-num" :style="{ color: s.color }">{{ s.value }}</div>
          <div class="stat-label">{{ s.label }}</div>
        </div>
      </el-col>
    </el-row>

    <el-tabs v-model="tab" class="admin-tabs">
      <!-- 商品管理 -->
      <el-tab-pane label="商品管理" name="items">
        <el-table :data="items" v-loading="loadingItems" stripe size="default">
          <el-table-column prop="id" label="ID" width="60" />
          <el-table-column prop="name" label="商品名" min-width="160" show-overflow-tooltip />
          <el-table-column prop="category" label="类别" width="100" />
          <el-table-column prop="itemCondition" label="成色" width="90" />
          <el-table-column prop="price" label="价格(元)" width="100">
            <template #default="{ row }">{{ Number(row.price).toFixed(2) }}</template>
          </el-table-column>
          <el-table-column prop="seller" label="卖家" width="100" />
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag :type="statusTag(row.status)">{{ statusText(row.status) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="190">
            <template #default="{ row }">
              <el-button
                v-if="row.status === 'ON_SALE'"
                size="small"
                type="warning"
                plain
                @click="toggleItem(row, 'OFF')"
              >下架</el-button>
              <el-button
                v-else
                size="small"
                type="success"
                plain
                @click="toggleItem(row, 'ON_SALE')"
              >上架</el-button>
              <el-button
                v-if="row.status !== 'SOLD'"
                size="small"
                plain
                @click="toggleItem(row, 'SOLD')"
              >标记已售</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <!-- 用户管理 -->
      <el-tab-pane label="用户管理" name="users">
        <el-table :data="users" v-loading="loadingUsers" stripe>
          <el-table-column prop="id" label="ID" width="60" />
          <el-table-column prop="username" label="用户名" min-width="110" />
          <el-table-column prop="name" label="昵称" min-width="110" />
          <el-table-column label="角色" width="130">
            <template #default="{ row }">
              <el-tag :type="row.role === 'ADMIN' ? 'danger' : 'info'">
                {{ row.role === 'ADMIN' ? '管理员' : '普通用户' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="createdAt" label="注册时间" min-width="160">
            <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="220">
            <template #default="{ row }">
              <el-button
                v-if="row.role === 'USER'"
                size="small"
                type="primary"
                plain
                @click="changeRole(row, 'ADMIN')"
              >设为管理员</el-button>
              <el-button
                v-else
                size="small"
                plain
                @click="changeRole(row, 'USER')"
              >取消管理员</el-button>
              <el-button
                v-if="row.id !== auth.userId"
                size="small"
                type="danger"
                plain
                @click="removeUser(row)"
              >删除</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script>
import {
  getAdminStats,
  getAdminItems,
  setAdminItemStatus,
  getAdminUsers,
  setAdminUserRole,
  deleteAdminUser
} from '../api'
import { ElMessage, ElMessageBox } from 'element-plus'
import auth from '../store/auth'
import { formatTime } from '../utils/format'

export default {
  name: 'AdminView',
  data() {
    return {
      auth,
      tab: 'items',
      stats: null,
      loadingItems: false,
      loadingUsers: false,
      items: [],
      users: []
    }
  },
  computed: {
    statCards() {
      const s = this.stats || {}
      return [
        { label: '商品总数', value: s.itemTotal ?? '-', color: '#006f4f' },
        { label: '在售', value: s.itemOnSale ?? '-', color: '#308a70' },
        { label: '已售', value: s.itemSold ?? '-', color: '#009dab' },
        { label: '下架', value: s.itemOff ?? '-', color: '#909399' },
        { label: '用户总数', value: s.userTotal ?? '-', color: '#e6901e' },
        { label: '管理员', value: s.adminCount ?? '-', color: '#c0392b' }
      ]
    }
  },
  created() {
    this.loadStats()
    this.loadItems()
    this.loadUsers()
  },
  methods: {
    async loadStats() {
      try {
        this.stats = await getAdminStats()
      } catch (e) {
        // 拦截器已提示
      }
    },
    async loadItems() {
      this.loadingItems = true
      try {
        this.items = await getAdminItems()
      } catch (e) {
        // 拦截器已提示
      } finally {
        this.loadingItems = false
      }
    },
    async loadUsers() {
      this.loadingUsers = true
      try {
        this.users = await getAdminUsers()
      } catch (e) {
        // 拦截器已提示
      } finally {
        this.loadingUsers = false
      }
    },
    async toggleItem(row, status) {
      try {
        await setAdminItemStatus(row.id, status)
        row.status = status
        this.loadStats()
        ElMessage.success(status === 'OFF' ? `已下架「${row.name}」` : `已上架「${row.name}」`)
      } catch (e) {
        // 拦截器已提示
      }
    },
    async changeRole(row, role) {
      try {
        await setAdminUserRole(row.id, role)
        row.role = role
        this.loadStats()
        ElMessage.success(role === 'ADMIN' ? `已将 ${row.username} 设为管理员` : `已取消 ${row.username} 的管理员`)
      } catch (e) {
        // 拦截器已提示
      }
    },
    async removeUser(row) {
      try {
        await ElMessageBox.confirm(`确定删除用户「${row.name}（${row.username}）」吗？`, '删除确认', {
          type: 'warning'
        })
      } catch (e) {
        return // 用户取消
      }
      try {
        await deleteAdminUser(row.id)
        this.users = this.users.filter((u) => u.id !== row.id)
        this.loadStats()
        ElMessage.success(`已删除用户 ${row.username}`)
      } catch (e) {
        // 拦截器已提示
      }
    },
    statusText(s) {
      return { ON_SALE: '在售', SOLD: '已售', OFF: '下架' }[s] || s
    },
    statusTag(s) {
      return { ON_SALE: 'success', SOLD: 'info', OFF: 'warning' }[s] || 'info'
    },
    formatTime
  }
}
</script>

<style scoped>
.admin-page {
  max-width: 1100px;
  margin: 0 auto;
  padding: 24px 16px 60px;
}

.page-header {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 20px;
}
.header-bar {
  width: 6px;
  height: 22px;
  border-radius: 3px;
  background: var(--njfu-accent, #e6901e);
}
.header-title {
  margin: 0;
  font-size: 22px;
  font-weight: 700;
  color: var(--njfu-primary, #006f4f);
}
.header-tip {
  font-size: 13px;
  color: #999;
}

.stat-row {
  margin-bottom: 20px;
}
.stat-card {
  text-align: center;
  padding: 18px 8px;
  background: #fff;
  border-radius: 10px;
  box-shadow: 0 2px 12px rgba(0, 111, 79, 0.08);
}
.stat-num {
  font-size: 30px;
  font-weight: 800;
}
.stat-label {
  margin-top: 6px;
  font-size: 13px;
  color: #666;
}

.admin-tabs :deep(.el-tabs__item.is-active) {
  color: var(--njfu-primary, #006f4f);
}
.admin-tabs :deep(.el-tabs__active-bar) {
  background: var(--njfu-primary, #006f4f);
}
</style>
