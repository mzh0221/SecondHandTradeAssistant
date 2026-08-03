<template>
  <div class="container page-body mine-page">
    <!-- 用户信息卡 -->
    <div class="user-card njfu-card">
      <div class="user-avatar">{{ auth.displayName.charAt(0) }}</div>
      <div class="user-meta">
        <div class="user-name">{{ auth.displayName }}</div>
        <div class="user-tip">账号：{{ auth.username }} · 收藏与浏览记录将驱动同类新品推送</div>
      </div>
      <div class="user-stats">
        <div class="stat-item">
          <b>{{ favorites.length }}</b>
          <span>收藏</span>
        </div>
        <div class="stat-item">
          <b>{{ browse.length }}</b>
          <span>浏览</span>
        </div>
        <div class="stat-item">
          <b>{{ unread }}</b>
          <span>未读推送</span>
        </div>
      </div>
    </div>

    <!-- 三个板块 -->
    <div class="mine-card njfu-card">
      <el-tabs v-model="activeTab" class="mine-tabs">
        <!-- 收藏列表 -->
        <el-tab-pane label="收藏列表" name="favorites">
          <div v-loading="loadingFav">
            <el-empty v-if="!loadingFav && favorites.length === 0" description="还没有收藏任何商品" />
            <div v-for="item in favorites" :key="item.id" class="mine-item" @click="goDetail(item.id)">
              <div class="mine-thumb" :style="{ background: gradientOf(item.category) }">
                <el-icon :size="24"><component :is="iconOf(item.category)" /></el-icon>
              </div>
              <div class="mine-info">
                <div class="mine-name">{{ item.name }}</div>
                <div class="mine-tags">
                  <el-tag size="small" effect="plain">{{ item.category }}</el-tag>
                  <el-tag size="small" effect="plain" class="tag-cond">{{ item.itemCondition }}</el-tag>
                  <span class="mine-seller">卖家：{{ item.seller }}</span>
                </div>
              </div>
              <div class="mine-right">
                <span class="price-text mine-price">¥{{ priceText(item.price) }}</span>
                <span class="mine-time">{{ formatTime(item.createdAt) }}</span>
              </div>
            </div>
          </div>
        </el-tab-pane>

        <!-- 浏览记录 -->
        <el-tab-pane label="浏览记录" name="browse">
          <div v-loading="loadingBrowse">
            <el-empty v-if="!loadingBrowse && browse.length === 0" description="暂无浏览记录" />
            <div v-for="item in browse" :key="item.id" class="mine-item" @click="goDetail(item.id)">
              <div class="mine-thumb" :style="{ background: gradientOf(item.category) }">
                <el-icon :size="24"><component :is="iconOf(item.category)" /></el-icon>
              </div>
              <div class="mine-info">
                <div class="mine-name">{{ item.name }}</div>
                <div class="mine-tags">
                  <el-tag size="small" effect="plain">{{ item.category }}</el-tag>
                  <el-tag size="small" effect="plain" class="tag-cond">{{ item.itemCondition }}</el-tag>
                  <span class="mine-seller">卖家：{{ item.seller }}</span>
                </div>
              </div>
              <div class="mine-right">
                <span class="price-text mine-price">¥{{ priceText(item.price) }}</span>
                <span class="mine-time">{{ formatTime(item.createdAt) }}</span>
              </div>
            </div>
          </div>
        </el-tab-pane>

        <!-- 推送消息（未读红点） -->
        <el-tab-pane name="notifications">
          <template #label>
            <span class="notify-tab">
              推送消息
              <el-badge v-if="unread > 0" :value="unread" :max="99" class="notify-badge" />
            </span>
          </template>
          <div v-loading="loadingNotify">
            <el-empty v-if="!loadingNotify && notifications.length === 0" description="暂时没有推送消息" />
            <div
              v-for="n in notifications"
              :key="n.id"
              class="mine-item notify-item"
              :class="{ 'is-unread': !n.read }"
              @click="goDetail(n.itemId)"
            >
              <div class="notify-dot" v-if="!n.read"></div>
              <div class="mine-info notify-info">
                <div class="mine-name notify-content">{{ n.content }}</div>
                <div class="notify-time">{{ formatTime(n.createdAt) }}</div>
              </div>
              <div class="mine-right">
                <span class="notify-go">查看商品 ›</span>
              </div>
            </div>
          </div>
        </el-tab-pane>
      </el-tabs>
    </div>
  </div>
</template>

<script>
import {
  getFavorites,
  getBrowseHistory,
  getNotifications
} from '../api'
import auth from '../store/auth'
import { iconOf, gradientOf } from '../utils/category'
import { priceText, formatTime } from '../utils/format'

export default {
  name: 'MineView',
  data() {
    return {
      activeTab: 'favorites',
      favorites: [],
      browse: [],
      notifications: [],
      unread: 0,
      loadingFav: false,
      loadingBrowse: false,
      loadingNotify: false
    }
  },
  created() {
    this.loadFavorites()
    this.loadBrowse()
    this.loadNotifications()
  },
  methods: {
    async loadFavorites() {
      this.loadingFav = true
      try {
        const data = await getFavorites(auth.userId)
        this.favorites = (data && data.list) || []
      } catch (e) {
        this.favorites = []
      } finally {
        this.loadingFav = false
      }
    },
    async loadBrowse() {
      this.loadingBrowse = true
      try {
        const data = await getBrowseHistory(auth.userId)
        this.browse = (data && data.list) || []
      } catch (e) {
        this.browse = []
      } finally {
        this.loadingBrowse = false
      }
    },
    async loadNotifications() {
      this.loadingNotify = true
      try {
        const data = await getNotifications(auth.userId)
        this.notifications = (data && data.list) || []
        this.unread = (data && data.unread) || 0
      } catch (e) {
        this.notifications = []
        this.unread = 0
      } finally {
        this.loadingNotify = false
      }
    },
    goDetail(id) {
      if (!id) return
      this.$router.push(`/detail/${id}`)
    },
    iconOf,
    gradientOf,
    priceText,
    formatTime
  }
}
</script>

<style scoped>
.mine-page {
  max-width: 1000px;
}

/* ---------- 用户卡 ---------- */
.user-card {
  display: flex;
  align-items: center;
  gap: 18px;
  padding: 22px 24px;
  margin-bottom: 20px;
  flex-wrap: wrap;
}

.user-avatar {
  width: 60px;
  height: 60px;
  border-radius: 50%;
  background: linear-gradient(135deg, #006f4f, #308a70);
  color: #ffffff;
  font-size: 26px;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.user-meta {
  flex: 1;
  min-width: 200px;
}

.user-name {
  font-size: 20px;
  font-weight: 700;
  color: #333333;
}

.user-tip {
  font-size: 12px;
  color: #999999;
  margin-top: 4px;
}

.user-stats {
  display: flex;
  gap: 26px;
}

.stat-item {
  text-align: center;
  display: flex;
  flex-direction: column;
}

.stat-item b {
  font-size: 22px;
  color: #006f4f;
}

.stat-item span {
  font-size: 12px;
  color: #666666;
}

/* ---------- 板块 ---------- */
.mine-card {
  padding: 18px 22px 20px;
}

.mine-tabs :deep(.el-tabs__item.is-active) {
  color: #006f4f;
}

.mine-tabs :deep(.el-tabs__active-bar) {
  background-color: #006f4f;
}

.mine-tabs :deep(.el-tabs__item:hover) {
  color: #308a70;
}

.notify-tab {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.mine-item {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 12px 8px;
  border-bottom: 1px solid #f0f2e8;
  cursor: pointer;
  transition: background-color 0.2s;
}

.mine-item:hover {
  background-color: #f7f9f3;
}

.mine-thumb {
  width: 64px;
  height: 64px;
  border-radius: 6px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: rgba(255, 255, 255, 0.9);
  flex-shrink: 0;
}

.mine-info {
  flex: 1;
  min-width: 0;
}

.mine-name {
  font-size: 15px;
  color: #333333;
  font-weight: 600;
  margin-bottom: 6px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.mine-tags {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.tag-cond {
  color: #308a70;
  border-color: #8cbbae;
}

.mine-seller {
  font-size: 12px;
  color: #999999;
}

.mine-right {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 6px;
  flex-shrink: 0;
}

.mine-price {
  font-size: 18px;
}

.mine-time {
  font-size: 12px;
  color: #999999;
}

/* 推送消息 */
.notify-item {
  position: relative;
  padding-left: 20px;
}

.notify-dot {
  position: absolute;
  left: 4px;
  top: 22px;
  width: 9px;
  height: 9px;
  border-radius: 50%;
  background: #e6901e;
}

.notify-content {
  white-space: normal;
}

.notify-time {
  font-size: 12px;
  color: #999999;
}

.notify-go {
  font-size: 13px;
  color: #009dab;
}
</style>
