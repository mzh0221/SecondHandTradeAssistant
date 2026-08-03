<template>
  <div class="home">
    <!-- 绿色渐变 Banner + 大搜索框 -->
    <section class="hero">
      <div class="container hero-inner">
        <h1 class="hero-title">让闲置在绿色校园里流动起来</h1>
        <p class="hero-sub">智能提取商品信息 · AI 辅助议价 · 长期记忆推送 · 绿色低碳循环</p>
        <div class="hero-search">
          <el-input
            v-model="keyword"
            size="large"
            placeholder="搜索想买的宝贝，如：平板 / 自行车 / 考研资料"
            clearable
            @keyup.enter="onSearch"
            @clear="onSearch"
          >
            <template #prefix><el-icon><Search /></el-icon></template>
            <template #append>
              <el-button class="search-btn" @click="onSearch">搜索</el-button>
            </template>
          </el-input>
        </div>
        <div class="hero-hot">
          <span class="hot-label">热门：</span>
          <a
            v-for="k in hotKeywords"
            :key="k"
            class="hot-item"
            @click.prevent="quickSearch(k)"
          >{{ k }}</a>
        </div>
      </div>
    </section>

    <div class="container page-body">
      <!-- 筛选区 -->
      <div class="filter-panel njfu-card">
        <div class="filter-row">
          <span class="filter-label">分类</span>
          <div class="cat-tabs">
            <button
              v-for="c in categories"
              :key="c"
              class="cat-tab"
              :class="{ active: category === c }"
              @click="setCategory(c)"
            >{{ c }}</button>
          </div>
        </div>
        <div class="filter-row">
          <span class="filter-label">价格区间</span>
          <div class="price-range">
            <el-input-number
              v-model="minPrice"
              :min="0"
              :max="999999"
              :precision="0"
              :controls="false"
              placeholder="最低价"
              class="price-input"
            />
            <span class="price-sep">—</span>
            <el-input-number
              v-model="maxPrice"
              :min="0"
              :max="999999"
              :precision="0"
              :controls="false"
              placeholder="最高价"
              class="price-input"
            />
            <el-button size="small" @click="onPriceConfirm">确定</el-button>
          </div>
          <div class="sort-box">
            <span class="filter-label">排序</span>
            <el-select v-model="sortValue" size="default" style="width: 150px" @change="resetAndFetch">
              <el-option label="默认最新" value="created_at_desc" />
              <el-option label="价格从低到高" value="price_asc" />
              <el-option label="价格从高到低" value="price_desc" />
            </el-select>
          </div>
        </div>
      </div>

      <!-- 板块标题：左侧橙色竖条 + 右侧“更多” -->
      <div class="section-header list-header">
        <span class="title">商品列表</span>
        <span class="more">共 {{ total }} 件在售</span>
      </div>

      <!-- 商品卡片网格 -->
      <div v-loading="loading" class="item-grid">
        <div
          v-for="item in list"
          :key="item.id"
          class="item-card njfu-card"
          @click="goDetail(item.id)"
        >
          <div class="card-thumb" :style="{ background: gradientOf(item.category) }">
            <el-icon :size="52" class="thumb-icon">
              <component :is="iconOf(item.category)" />
            </el-icon>
            <span class="thumb-cat">{{ item.category }}</span>
            <span v-if="item.status === 'SOLD'" class="thumb-sold">已售</span>
          </div>
          <div class="card-body">
            <div class="card-name ellipsis-2">{{ item.name }}</div>
            <div class="card-row">
              <el-tag size="small" effect="plain" class="cond-tag">{{ item.itemCondition }}</el-tag>
              <span class="price-text card-price">¥{{ priceText(item.price) }}</span>
            </div>
            <div class="card-meta">
              <span class="meta-seller"><el-icon><User /></el-icon> {{ item.seller }}</span>
              <span class="meta-time">{{ formatTime(item.createdAt) }}</span>
            </div>
          </div>
        </div>
      </div>

      <el-empty v-if="!loading && list.length === 0" description="暂无符合条件的商品" />

      <!-- 分页 -->
      <el-pagination
        v-if="total > 0"
        background
        layout="total, prev, pager, next, jumper"
        :total="total"
        :page-size="size"
        :current-page="page"
        @current-change="onPageChange"
      />
    </div>
  </div>
</template>

<script>
import { getItems } from '../api'
import { Search, User } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { CATEGORIES, ALL_CATEGORY, iconOf, gradientOf } from '../utils/category'
import { priceText, formatDate } from '../utils/format'

export default {
  name: 'HomeView',
  components: { Search, User },
  data() {
    return {
      categories: CATEGORIES,
      hotKeywords: ['平板', '自行车', '考研资料', '篮球', '宿舍好物'],
      keyword: '',
      category: ALL_CATEGORY,
      minPrice: null,
      maxPrice: null,
      sortValue: 'created_at_desc',
      page: 1,
      size: 12,
      total: 0,
      list: [],
      loading: false
    }
  },
  computed: {
    sortBy() {
      return this.sortValue.startsWith('price') ? 'price' : 'created_at'
    },
    sortOrder() {
      return this.sortValue.endsWith('asc') ? 'asc' : 'desc'
    }
  },
  created() {
    this.fetchItems()
  },
  methods: {
    async fetchItems() {
      this.loading = true
      const params = {
        page: this.page,
        size: this.size,
        keyword: this.keyword || undefined,
        category: this.category === ALL_CATEGORY ? undefined : this.category,
        minPrice: this.minPrice || undefined,
        maxPrice: this.maxPrice || undefined,
        sortBy: this.sortBy,
        sortOrder: this.sortOrder
      }
      try {
        const data = await getItems(params)
        this.list = (data && data.list) || []
        this.total = (data && data.total) || 0
      } catch (e) {
        this.list = []
        this.total = 0
      } finally {
        this.loading = false
      }
    },
    resetAndFetch() {
      this.page = 1
      this.fetchItems()
    },
    onSearch() {
      this.resetAndFetch()
    },
    quickSearch(k) {
      this.keyword = k
      this.resetAndFetch()
    },
    setCategory(c) {
      this.category = c
      this.resetAndFetch()
    },
    onPriceConfirm() {
      if (this.minPrice !== null && this.maxPrice !== null && this.minPrice > this.maxPrice) {
        ElMessage.warning('最低价不能高于最高价')
        return
      }
      this.resetAndFetch()
    },
    onPageChange(p) {
      this.page = p
      this.fetchItems()
      window.scrollTo({ top: 320, behavior: 'smooth' })
    },
    goDetail(id) {
      this.$router.push(`/detail/${id}`)
    },
    iconOf,
    gradientOf,
    priceText,
    formatTime: formatDate
  }
}
</script>

<style scoped>
/* ---------- Banner ---------- */
.hero {
  background: linear-gradient(135deg, #006f4f 0%, #0f7f5e 45%, #308a70 100%);
  padding: 56px 0 48px;
  color: #ffffff;
}

.hero-inner {
  text-align: center;
}

.hero-title {
  margin: 0 0 10px;
  font-size: 32px;
  font-weight: 700;
  letter-spacing: 2px;
}

.hero-sub {
  margin: 0 0 26px;
  font-size: 15px;
  color: #cfe6dc;
  letter-spacing: 1px;
}

.hero-search {
  max-width: 640px;
  margin: 0 auto;
}

.hero-search :deep(.el-input__wrapper) {
  border-radius: 6px 0 0 6px;
  padding: 6px 12px;
  box-shadow: 0 4px 14px rgba(0, 0, 0, 0.18);
}

.hero-search :deep(.el-input-group__append) {
  border-radius: 0 6px 6px 0;
  background: #e6901e;
  border: none;
  box-shadow: 0 4px 14px rgba(0, 0, 0, 0.18);
}

.search-btn {
  color: #ffffff !important;
  font-size: 16px;
  font-weight: 700;
  background: transparent;
  border: none;
}

.search-btn:hover {
  background: rgba(255, 255, 255, 0.15);
}

.hero-hot {
  margin-top: 18px;
  font-size: 13px;
  color: #cfe6dc;
}

.hot-label {
  margin-right: 4px;
}

.hot-item {
  color: #eaf4ef;
  margin: 0 8px;
  cursor: pointer;
}

.hot-item:hover {
  color: #f2b25c;
  text-decoration: underline;
}

/* ---------- 筛选区 ---------- */
.filter-panel {
  padding: 16px 20px;
  margin-bottom: 22px;
}

.filter-row {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  padding: 6px 0;
}

.filter-label {
  font-size: 14px;
  color: #666666;
  font-weight: 600;
  flex-shrink: 0;
}

.cat-tabs {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.cat-tab {
  padding: 6px 18px;
  border: 1px solid #d8dcd0;
  background: #ffffff;
  color: #333333;
  font-size: 14px;
  border-radius: 4px;
  cursor: pointer;
  transition: all 0.2s;
}

.cat-tab:hover {
  border-color: #006f4f;
  color: #006f4f;
}

.cat-tab.active {
  background: #006f4f;
  border-color: #006f4f;
  color: #ffffff;
  font-weight: 600;
}

.price-range {
  display: flex;
  align-items: center;
  gap: 6px;
}

.price-input {
  width: 110px;
}

.price-sep {
  color: #999999;
}

.sort-box {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-left: auto;
}

/* ---------- 列表 ---------- */
.list-header {
  margin-top: 4px;
}

.item-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 18px;
  min-height: 160px;
}

@media (max-width: 1100px) {
  .item-grid { grid-template-columns: repeat(3, 1fr); }
}

@media (max-width: 800px) {
  .item-grid { grid-template-columns: repeat(2, 1fr); }
}

.item-card {
  cursor: pointer;
  overflow: hidden;
  display: flex;
  flex-direction: column;
}

.card-thumb {
  position: relative;
  height: 150px;
  display: flex;
  align-items: center;
  justify-content: center;
}

.thumb-icon {
  color: rgba(255, 255, 255, 0.85);
}

.thumb-cat {
  position: absolute;
  left: 10px;
  top: 10px;
  background: rgba(0, 0, 0, 0.28);
  color: #ffffff;
  font-size: 12px;
  padding: 2px 10px;
  border-radius: 12px;
}

.thumb-sold {
  position: absolute;
  right: 10px;
  top: 10px;
  background: #e6901e;
  color: #ffffff;
  font-size: 12px;
  padding: 2px 10px;
  border-radius: 12px;
}

.card-body {
  padding: 12px 14px 10px;
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.card-name {
  font-size: 15px;
  color: #333333;
  font-weight: 600;
  line-height: 1.4;
  min-height: 42px;
}

.card-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.cond-tag {
  color: #308a70;
  border-color: #8cbbae;
}

.card-price {
  font-size: 18px;
}

.card-meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 12px;
  color: #999999;
  border-top: 1px dashed #e8eae0;
  padding-top: 8px;
}

.meta-seller {
  display: flex;
  align-items: center;
  gap: 3px;
}
</style>
