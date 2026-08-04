-- ============================================================
-- 校园二手交易智能助手 数据库建表脚本
-- 数据库：MySQL 8.x | 字符集：utf8mb4
-- 表：users / item / bargain_session / bargain_message / user_log
-- ============================================================
-- 连接字符集统一为 utf8mb4，避免中文乱码
SET NAMES utf8mb4;

CREATE DATABASE IF NOT EXISTS second_hand_trade
  DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE second_hand_trade;

DROP TABLE IF EXISTS message;
DROP TABLE IF EXISTS bargain_message;
DROP TABLE IF EXISTS bargain_session;
DROP TABLE IF EXISTS user_log;
DROP TABLE IF EXISTS item;
DROP TABLE IF EXISTS users;

-- 用户（登录账号体系：username 唯一，password_hash 为 BCrypt 哈希，role 区分普通用户/管理员）
CREATE TABLE users (
  id           BIGINT AUTO_INCREMENT PRIMARY KEY,
  username     VARCHAR(50)  NOT NULL COMMENT '登录用户名（唯一）',
  name         VARCHAR(50)  NOT NULL COMMENT '昵称/展示名',
  password_hash VARCHAR(100) NOT NULL COMMENT 'BCrypt 密码哈希',
  role         VARCHAR(10)  NOT NULL DEFAULT 'USER' COMMENT '角色：USER普通用户/ADMIN管理员',
  avatar       VARCHAR(255) DEFAULT NULL,
  created_at   DATETIME     DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 商品表
CREATE TABLE item (
  id             BIGINT AUTO_INCREMENT PRIMARY KEY,
  name           VARCHAR(100)  NOT NULL COMMENT '商品名',
  category       VARCHAR(20)   NOT NULL COMMENT '类别：数码电子/教材书籍/生活用品/运动户外/服饰箱包',
  item_condition VARCHAR(10)   NOT NULL COMMENT '成色：全新/九成新/八成新/七成新/六成新',
  price          DECIMAL(10,2) NOT NULL COMMENT '价格（元）',
  description    VARCHAR(1000) DEFAULT NULL COMMENT '详细描述',
  seller         VARCHAR(50)   NOT NULL COMMENT '卖家昵称（冗余展示）',
  seller_id      BIGINT        NOT NULL COMMENT '卖家用户ID（users.id，发布时由登录账号绑定）',
  status         VARCHAR(10)   NOT NULL DEFAULT 'ON_SALE' COMMENT 'ON_SALE在售/SOLD已售/OFF下架',
  created_at     DATETIME      DEFAULT CURRENT_TIMESTAMP COMMENT '发布时间',
  KEY idx_category (category),
  KEY idx_price (price),
  KEY idx_created (created_at),
  KEY idx_seller (seller_id),
  -- 删除用户时其发布的商品级联删除（商品→议价会话→议价消息→行为日志全链自动清理）
  CONSTRAINT fk_item_seller FOREIGN KEY (seller_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 议价会话（状态机核心表）
-- 外键说明：item_id/buyer_id 级联删除（ON DELETE CASCADE），
-- 管理端删除用户/商品时数据自动清理（与 AdminService 手动清理顺序不冲突）
CREATE TABLE bargain_session (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  item_id       BIGINT        NOT NULL,
  buyer_id      BIGINT        NOT NULL COMMENT '买家（users.id）',
  seller_name   VARCHAR(50)   NOT NULL COMMENT '卖家名（冗余自 item.seller）',
  item_name     VARCHAR(100)  NOT NULL COMMENT '商品名（冗余，便于会话列表展示）',
  current_price DECIMAL(10,2) NOT NULL COMMENT '当前协商价',
  status        VARCHAR(20)   NOT NULL DEFAULT 'NEGOTIATING' COMMENT 'NEGOTIATING议价中/ACCEPTED成交/REJECTED结束',
  created_at    DATETIME      DEFAULT CURRENT_TIMESTAMP,
  updated_at    DATETIME      DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  KEY idx_item (item_id),
  KEY idx_buyer (buyer_id),
  CONSTRAINT fk_session_item FOREIGN KEY (item_id) REFERENCES item(id) ON DELETE CASCADE,
  CONSTRAINT fk_session_buyer FOREIGN KEY (buyer_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 议价消息流水（每次出价/还价/接受/拒绝都落一条，用于前端聊天窗）
CREATE TABLE bargain_message (
  id         BIGINT AUTO_INCREMENT PRIMARY KEY,
  session_id BIGINT        NOT NULL,
  sender     VARCHAR(10)   NOT NULL COMMENT 'BUYER/SELLER',
  role       VARCHAR(10)   NOT NULL COMMENT 'OFFER出价/COUNTER还价/ACCEPT接受/REJECT拒绝',
  price      DECIMAL(10,2) DEFAULT NULL COMMENT '本次报价（接受/拒绝可为空）',
  content    VARCHAR(500)  DEFAULT NULL COMMENT '话术内容',
  created_at DATETIME      DEFAULT CURRENT_TIMESTAMP,
  KEY idx_session (session_id),
  CONSTRAINT fk_message_session FOREIGN KEY (session_id) REFERENCES bargain_session(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 用户行为日志（收藏/浏览，长期记忆：驱动“同类商品新上架主动推送”）
CREATE TABLE user_log (
  id          BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id     BIGINT      NOT NULL,
  item_id     BIGINT      NOT NULL,
  action_type VARCHAR(10) NOT NULL COMMENT 'FAVORITE收藏/BROWSE浏览',
  created_at  DATETIME    DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_user_item_action (user_id, item_id, action_type),
  KEY idx_user (user_id),
  CONSTRAINT fk_log_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  CONSTRAINT fk_log_item FOREIGN KEY (item_id) REFERENCES item(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 站内信（用户间私信：买家/卖家在详情页“联系卖家”或消息页发起）
CREATE TABLE message (
  id          BIGINT AUTO_INCREMENT PRIMARY KEY,
  sender_id   BIGINT        NOT NULL COMMENT '发送方（users.id）',
  receiver_id BIGINT        NOT NULL COMMENT '接收方（users.id）',
  content     VARCHAR(500)  NOT NULL COMMENT '消息内容',
  item_id     BIGINT        DEFAULT NULL COMMENT '关联商品（可空，来自详情页联系卖家）',
  is_read     TINYINT(1)    NOT NULL DEFAULT 0 COMMENT '是否已读：0未读/1已读',
  created_at  DATETIME      DEFAULT CURRENT_TIMESTAMP,
  KEY idx_sender (sender_id),
  KEY idx_receiver (receiver_id),
  KEY idx_read (receiver_id, is_read),
  CONSTRAINT fk_msg_sender FOREIGN KEY (sender_id) REFERENCES users(id) ON DELETE CASCADE,
  CONSTRAINT fk_msg_receiver FOREIGN KEY (receiver_id) REFERENCES users(id) ON DELETE CASCADE,
  CONSTRAINT fk_msg_item FOREIGN KEY (item_id) REFERENCES item(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 种子用户（密码统一为 123456，BCrypt 哈希；user1/user2/user3 为普通用户，admin 为管理员）
-- 全部种子商品的卖家（seller_id）由 init_data.sql 按昵称分配到这 4 个保留用户名下
INSERT INTO users (id, username, name, password_hash, role) VALUES
  (1, 'user1', '水杉学长',   '$2b$12$j50.7WnnX5P12NQIajhETuAG815PioM8i.r1T86odTFN0DJ.nPFnS', 'USER'),
  (2, 'user2', '梧桐学姐',   '$2b$12$qeE4jWqRfGdsmGknxHK3ru0vjZWMp/Vf0x1lexlNKaHbvekMJ6P1O', 'USER'),
  (3, 'user3', '砚湖边的猫', '$2b$12$Ubmk62JqqqTd9znilL33d.1Np/ZXRWIOiMAh46gjD7DTHSu0enPY6', 'USER'),
  (4, 'admin', '平台管理员', '$2b$12$z9JzIgWj4LQFz6u4wRqD..5CoyzbUFFWa6b.x2HM9wg10El6Uc9Wu', 'ADMIN');
