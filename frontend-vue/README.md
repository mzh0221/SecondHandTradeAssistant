# frontend-vue — 校园二手交易智能助手前端

> 负责人：C（本模块 README 作者）· Vue 3 单页应用，端口 3000

面向学生的二手交易操作界面，覆盖首页浏览搜索、商品发布（智能提取 + AI 润色）、详情与价格评估、议价聊天、我的收藏、管理后台全流程。视觉风格致敬南京林业大学官网。

## 技术栈

Vue 3（Composition API）、Vue Router 4、Element Plus、Axios、@vue/cli 5。无额外状态库，登录态用轻量 store 模块（`src/store/auth.js`）管理。

## 目录结构

```
frontend-vue/src/
├── api/index.js        # Axios 实例与全部接口封装（统一 /api 前缀与 token 头）
├── store/auth.js       # 登录态管理（token + 用户信息，sessionStorage 按标签页隔离存储）
├── router/index.js     # 路由与登录守卫（未登录访问需鉴权页跳转登录）
├── views/              # 页面组件
│   ├── HomeView.vue        # 首页：搜索/筛选/排序/分页
│   ├── LoginView.vue       # 登录/注册
│   ├── PublishView.vue     # 发布：智能提取 + AI 润色 + 必填校验
│   ├── DetailView.vue      # 详情：价格评估卡片 + 联系卖家（议价并入消息页）
│   ├── MineView.vue        # 我的：我发布的/我购买的/收藏列表/浏览记录
│   ├── MessageView.vue     # 消息：站内信会话 + 议价面板 + 置顶系统通知（推送）
│   ├── AdminView.vue       # 管理后台（role=ADMIN 可见）
│   └── NotFoundView.vue    # 404
├── utils/              # category.js 类别字典、format.js 时间/价格格式化
├── App.vue             # 根组件（导航栏 + 路由出口）
└── main.js             # 入口
```

## 页面与功能

| 页面 | 功能 |
| --- | --- |
| 首页 | 关键词模糊搜索、类别/价格区间筛选、按价格/时间排序、分页 |
| 登录/注册 | BCrypt 登录（后端校验），token 存 sessionStorage |
| 发布 | 描述一键智能提取（调 `/api/items/extract`）、AI 润色（经 Java 转发 `/polish`）、类别/成色/价格必填校验；卖家昵称只读（以登录账号为准） |
| 详情 | 商品信息 + 价格评估卡片（均值/参考区间/三档建议/数据来源）+ 「联系卖家」直达消息页（携带商品上下文，聊天窗内直接议价） |
| 我的 | 用户信息卡 + 四个 tab：我发布的（在售/已售标签）、我购买的（成交记录）、收藏列表、浏览记录 |
| 消息 | 左侧会话列表（未读角标）+ 右侧聊天窗：私信与议价消息统一时间轴，底部议价面板（发起/出价/还价/AI 话术；接受并成交仅卖家可见，买家不能自成交；拒绝双方可用，无"当前角色"选择，身份由后端自动判定）；置顶「系统通知」承载收藏/浏览类目的新品推送（查看即已读） |
| 管理后台 | 平台统计、商品上下架、用户角色管理、删除用户 |

## 本地启动

```bash
cd frontend-vue
npm install
npm run serve          # 开发模式，http://localhost:3000
npm run build          # 生产构建，产物在 dist/
```

## 代理配置

`vue.config.js` 的 devServer 代理，开发时前端无需关心跨域：

| 前缀 | 目标 | 说明 |
| --- | --- | --- |
| `/api` | `http://localhost:8080` | Java 后端（商品/议价/用户行为/认证/管理） |
| `/ai` | `http://localhost:8000`（rewrite 去掉 `/ai`） | Python AI 服务，仅备用，正常流量经 Java 转发 |

## 登录态与守卫

- 登录成功将 token 与用户信息写入 `sessionStorage`，Axios 请求拦截器自动附带 `Authorization: Bearer {token}`；
- 路由守卫：访问「发布/我的/消息」等需登录页面时未登录则跳转 `/login`，登录后回跳原页面；
- 401 响应统一拦截跳转登录页。

## 与后端的依赖

正常演示需 Java 后端（:8080）与数据库就绪；AI 润色/话术依赖 Python 服务（:8000），未启动时按钮报错提示或功能不可用，不影响其他页面。
