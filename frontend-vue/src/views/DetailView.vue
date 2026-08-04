<template>
  <div class="container page-body detail-page" v-loading="loading">
    <template v-if="item">
      <!-- 商品信息 -->
      <div class="detail-main njfu-card">
        <div class="detail-left">
          <div class="detail-thumb" :style="{ background: gradientOf(item.category) }">
            <el-icon :size="72" class="thumb-icon">
              <component :is="iconOf(item.category)" />
            </el-icon>
            <span v-if="item.status === 'SOLD'" class="thumb-sold">已售</span>
          </div>
          <div class="detail-thumb-tip">实拍图请以实物为准，本图为类别示意</div>
        </div>

        <div class="detail-right">
          <h1 class="detail-name">{{ item.name }}</h1>
          <div class="detail-tags">
            <el-tag effect="plain" class="tag-cat">{{ item.category }}</el-tag>
            <el-tag effect="plain" class="tag-cond">{{ item.itemCondition }}</el-tag>
            <el-tag
              :type="item.status === 'ON_SALE' ? 'success' : 'info'"
              effect="light"
              size="small"
            >{{ item.status === 'ON_SALE' ? '在售' : '已售' }}</el-tag>
          </div>

          <div class="detail-price-row">
            <span class="detail-price-label">价格</span>
            <span class="price-text detail-price">¥{{ priceText(item.price) }}</span>
          </div>

          <div class="detail-info">
            <div class="info-line">
              <span class="info-label">卖家</span>
              <span class="info-value">{{ item.seller }}</span>
            </div>
            <div class="info-line">
              <span class="info-label">发布时间</span>
              <span class="info-value">{{ formatTime(item.createdAt) }}</span>
            </div>
            <div class="info-line info-desc">
              <span class="info-label">描述</span>
              <span class="info-value desc-text">{{ item.description || '卖家很懒，什么都没写～' }}</span>
            </div>
          </div>

          <div class="detail-actions">
            <el-button
              size="large"
              :type="favorited ? 'warning' : 'primary'"
              :plain="favorited"
              :loading="favLoading"
              @click="onToggleFavorite"
            >
              <el-icon style="margin-right: 6px">
                <StarFilled v-if="favorited" />
                <Star v-else />
              </el-icon>
              {{ favorited ? '已收藏' : '收藏' }}
            </el-button>
            <el-button
              v-if="canContactSeller"
              size="large"
              type="success"
              plain
              @click="onContactSeller"
            >
              <el-icon style="margin-right: 6px"><ChatDotRound /></el-icon>
              联系卖家
            </el-button>
          </div>
        </div>
      </div>

      <!-- 价格评估卡片 -->
      <div class="detail-bottom">
        <div class="eval-card njfu-card">
          <div class="section-header eval-header">
            <span class="title">价格评估</span>
            <span class="more">AI 大数据参考</span>
          </div>

          <div v-if="hasEvaluation" class="eval-body">
            <div class="eval-row">
              <span class="eval-label">参考区间</span>
              <span class="eval-range">
                <b class="text-orange">¥{{ priceText(evaluation.referenceRange[0]) }}</b>
                <span class="eval-sep"> — </span>
                <b class="text-orange">¥{{ priceText(evaluation.referenceRange[1]) }}</b>
              </span>
            </div>
            <div class="eval-row">
              <span class="eval-label">同类均价</span>
              <span class="eval-value">¥{{ priceText(evaluation.meanPrice) }}</span>
            </div>
            <div class="eval-row">
              <span class="eval-label">同类样本</span>
              <span class="eval-value">{{ evaluation.sameCategoryCount }} 件「{{ item.category }}」商品</span>
            </div>
            <div class="eval-advice" :class="adviceClass">
              <el-icon><InfoFilled /></el-icon>
              <span>{{ evaluation.adviceText }}</span>
            </div>
            <div class="eval-note">{{ evaluation.basisText || '评估由后端基于同类商品数据计算，仅供参考' }}</div>
          </div>

          <div v-else class="eval-body eval-empty">{{ evaluation && evaluation.adviceText ? evaluation.adviceText : '暂无评估数据' }}</div>
        </div>
      </div>
    </template>

    <!-- 商品不存在 / 加载失败空态 -->
    <el-empty v-else-if="!loading" description="商品不存在或已下架">
      <el-button type="primary" @click="$router.push('/')">返回首页</el-button>
    </el-empty>
  </div>
</template>

<script>
import { getItem, toggleFavorite, getFavorites, recordBrowse } from '../api'
import { Star, StarFilled, InfoFilled, ChatDotRound } from '@element-plus/icons-vue'
import { useRouter } from 'vue-router'
import auth from '../store/auth'
import { iconOf, gradientOf } from '../utils/category'
import { priceText, formatTime } from '../utils/format'

export default {
  name: 'DetailView',
  components: { Star, StarFilled, InfoFilled, ChatDotRound },
  setup() {
    const router = useRouter()
    return { router }
  },
  data() {
    return {
      loading: true,
      item: null,
      evaluation: null,
      favorited: false,
      favLoading: false
    }
  },
  computed: {
    isLoggedIn() {
      return auth.isLoggedIn
    },
    /** 是否展示"联系卖家"：已登录且商品已绑定卖家账号，且不是自己发布的商品 */
    canContactSeller() {
      if (!this.item || !this.item.sellerId) return false
      return !(this.isLoggedIn && String(this.item.sellerId) === String(auth.userId))
    },
    /** 是否有完整评估数据（referenceRange 至少两项），否则展示空态 */
    hasEvaluation() {
      const e = this.evaluation
      return !!(e && Array.isArray(e.referenceRange) && e.referenceRange.length >= 2)
    },
    adviceClass() {
      const a = this.evaluation && this.evaluation.advice
      if (a === 'LOW') return 'advice-low'
      if (a === 'HIGH') return 'advice-high'
      return 'advice-ok'
    }
  },
  created() {
    this.init()
  },
  methods: {
    async init() {
      this.loading = true
      const id = this.$route.params.id
      try {
        // 未登录时不加载收藏态、不记录浏览（避免 401 干扰页面）
        const fav = this.isLoggedIn
          ? getFavorites(auth.userId).catch(() => ({ list: [] }))
          : Promise.resolve({ list: [] })
        const [item, favRes] = await Promise.all([getItem(id), fav])
        this.item = item
        this.evaluation = item.evaluation || null
        const favList = (favRes && favRes.list) || []
        this.favorited = favList.some((f) => String(f.id) === String(id))
        // 记录浏览（后端长期记忆：驱动同类新品推送）
        if (this.isLoggedIn) {
          recordBrowse(auth.userId, id).catch(() => {})
        }
      } catch (e) {
        // 商品不存在或后端异常：拦截器已提示，保持空态
        this.item = null
      } finally {
        this.loading = false
      }
    },
    /** 未登录时引导去登录，登录后回跳当前商品页 */
    requireLogin() {
      if (this.isLoggedIn) return true
      this.router.push({ name: 'login', query: { redirect: this.$route.fullPath } })
      return false
    },
    async onToggleFavorite() {
      if (!this.requireLogin()) return
      this.favLoading = true
      try {
        const data = await toggleFavorite(auth.userId, this.item.id)
        this.favorited = !!(data && data.favorited)
      } catch (e) {
        // 拦截器已提示
      } finally {
        this.favLoading = false
      }
    },
    /** 跳转消息页，直接打开与卖家的会话（携带商品上下文，聊天窗内可直接议价） */
    onContactSeller() {
      if (!this.requireLogin()) return
      this.router.push({
        name: 'messages',
        query: {
          to: this.item.sellerId,
          name: this.item.seller,
          itemId: this.item.id,
          itemName: this.item.name
        }
      })
    },
    iconOf,
    gradientOf,
    priceText,
    formatTime
  }
}
</script>

<style scoped>
.detail-page {
  max-width: 1100px;
}

.detail-main {
  display: flex;
  gap: 28px;
  padding: 24px;
  margin-bottom: 20px;
  flex-wrap: wrap;
}

.detail-left {
  flex: 0 0 340px;
}

.detail-thumb {
  height: 280px;
  border-radius: 6px;
  display: flex;
  align-items: center;
  justify-content: center;
  position: relative;
}

.thumb-icon {
  color: rgba(255, 255, 255, 0.85);
}

.thumb-sold {
  position: absolute;
  right: 12px;
  top: 12px;
  background: #e6901e;
  color: #ffffff;
  font-size: 13px;
  padding: 3px 14px;
  border-radius: 14px;
}

.detail-thumb-tip {
  font-size: 12px;
  color: #999999;
  text-align: center;
  margin-top: 8px;
}

.detail-right {
  flex: 1;
  min-width: 300px;
}

.detail-name {
  font-size: 24px;
  color: #333333;
  margin: 0 0 12px;
  line-height: 1.4;
}

.detail-tags {
  display: flex;
  gap: 8px;
  margin-bottom: 18px;
}

.tag-cat {
  color: #006f4f;
  border-color: #006f4f;
}

.tag-cond {
  color: #308a70;
  border-color: #8cbbae;
}

.detail-price-row {
  display: flex;
  align-items: baseline;
  gap: 12px;
  background: #f8faf4;
  border-left: 4px solid #e6901e;
  padding: 14px 16px;
  border-radius: 4px;
  margin-bottom: 18px;
}

.detail-price-label {
  font-size: 14px;
  color: #666666;
}

.detail-price {
  font-size: 30px;
}

.detail-info {
  margin-bottom: 18px;
}

.info-line {
  display: flex;
  padding: 6px 0;
  font-size: 14px;
}

.info-label {
  width: 80px;
  color: #666666;
  flex-shrink: 0;
}

.info-value {
  color: #333333;
}

.desc-text {
  line-height: 1.7;
}

.detail-bottom {
  display: block;
}

/* ---------- 评估卡片 ---------- */
.eval-card {
  padding: 18px;
}

.eval-header {
  margin-bottom: 12px;
}

.eval-header .title {
  font-size: 17px;
}

.eval-body {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.eval-row {
  display: flex;
  align-items: baseline;
  font-size: 14px;
}

.eval-label {
  width: 72px;
  color: #666666;
  flex-shrink: 0;
}

.eval-range {
  font-size: 17px;
}

.eval-sep {
  color: #cccccc;
  margin: 0 4px;
}

.eval-value {
  color: #333333;
}

.eval-advice {
  display: flex;
  align-items: flex-start;
  gap: 6px;
  padding: 10px 12px;
  border-radius: 6px;
  font-size: 13px;
  line-height: 1.5;
}

.advice-low {
  background: #e7f4ec;
  color: #006f4f;
  border: 1px solid #bfe0d0;
}

.advice-ok {
  background: #e6f5f6;
  color: #009dab;
  border: 1px solid #bfe4e6;
}

.advice-high {
  background: #fdf3e3;
  color: #d67f10;
  border: 1px solid #f3ddb4;
}

.eval-note {
  font-size: 12px;
  color: #999999;
}

.eval-empty {
  color: #999999;
  text-align: center;
  padding: 30px 0;
}
</style>
