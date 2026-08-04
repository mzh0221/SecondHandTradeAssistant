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
          <b>{{ published.length }}</b>
          <span>发布</span>
        </div>
        <div class="stat-item">
          <b>{{ purchased.length }}</b>
          <span>购买</span>
        </div>
        <div class="stat-item">
          <b>{{ favorites.length }}</b>
          <span>收藏</span>
        </div>
        <div class="stat-item">
          <b>{{ browse.length }}</b>
          <span>浏览</span>
        </div>
      </div>
    </div>

    <!-- 四个板块 -->
    <div class="mine-card njfu-card">
      <el-tabs v-model="activeTab" class="mine-tabs">
        <!-- 我发布的 -->
        <el-tab-pane label="我发布的" name="published">
          <div v-loading="loadingPublished">
            <el-empty v-if="!loadingPublished && published.length === 0" description="还没有发布过商品，去首页发布一件吧" />
            <div v-for="item in published" :key="item.id" class="mine-item" @click="goDetail(item.id)">
              <div class="mine-thumb" :style="{ background: gradientOf(item.category) }">
                <el-icon :size="24"><component :is="iconOf(item.category)" /></el-icon>
              </div>
              <div class="mine-info">
                <div class="mine-name">
                  {{ item.name }}
                  <el-tag
                    size="small"
                    :type="item.status === 'ON_SALE' ? 'success' : 'info'"
                    effect="light"
                    class="status-tag"
                  >{{ item.status === 'ON_SALE' ? '在售' : '已售' }}</el-tag>
                </div>
                <div class="mine-tags">
                  <el-tag size="small" effect="plain">{{ item.category }}</el-tag>
                  <el-tag size="small" effect="plain" class="tag-cond">{{ item.itemCondition }}</el-tag>
                </div>
              </div>
              <div class="mine-right">
                <span class="price-text mine-price">¥{{ priceText(item.price) }}</span>
                <span class="mine-time">{{ formatTime(item.createdAt) }}</span>
              </div>
            </div>
          </div>
        </el-tab-pane>

        <!-- 我购买的 -->
        <el-tab-pane label="我购买的" name="purchased">
          <div v-loading="loadingPurchased">
            <el-empty v-if="!loadingPurchased && purchased.length === 0" description="还没有成交记录，看到心仪商品就去议价吧" />
            <div v-for="item in purchased" :key="item.id" class="mine-item" @click="goDetail(item.id)">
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
      </el-tabs>
    </div>
  </div>
</template>

<script>
import {
  getFavorites,
  getBrowseHistory,
  getPublished,
  getPurchased
} from '../api'
import auth from '../store/auth'
import { iconOf, gradientOf } from '../utils/category'
import { priceText, formatTime } from '../utils/format'

export default {
  name: 'MineView',
  data() {
    return {
      auth,
      activeTab: 'published',
      published: [],
      purchased: [],
      favorites: [],
      browse: [],
      loadingPublished: false,
      loadingPurchased: false,
      loadingFav: false,
      loadingBrowse: false
    }
  },
  created() {
    this.loadPublished()
    this.loadPurchased()
    this.loadFavorites()
    this.loadBrowse()
  },
  methods: {
    async loadPublished() {
      this.loadingPublished = true
      try {
        const data = await getPublished(auth.userId)
        this.published = (data && data.list) || []
      } catch (e) {
        this.published = []
      } finally {
        this.loadingPublished = false
      }
    },
    async loadPurchased() {
      this.loadingPurchased = true
      try {
        const data = await getPurchased(auth.userId)
        this.purchased = (data && data.list) || []
      } catch (e) {
        this.purchased = []
      } finally {
        this.loadingPurchased = false
      }
    },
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

.status-tag {
  margin-left: 6px;
  vertical-align: 1px;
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
</style>
