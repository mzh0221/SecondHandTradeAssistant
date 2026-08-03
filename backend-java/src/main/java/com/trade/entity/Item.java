package com.trade.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 商品实体，对应表 item。
 * 注意：数据库下划线字段（item_condition / created_at）由
 * mybatis map-underscore-to-camel-case 自动映射为驼峰属性。
 */
@Data
public class Item {

    /** 商品ID */
    private Long id;

    /** 商品名 */
    private String name;

    /** 类别：数码电子/教材书籍/生活用品/运动户外/服饰箱包 */
    private String category;

    /** 成色：全新/九成新/八成新/七成新/六成新 */
    private String itemCondition;

    /** 价格（元） */
    private BigDecimal price;

    /** 详细描述 */
    private String description;

    /** 卖家昵称 */
    private String seller;

    /** 卖家用户ID（users.id，关联登录账号；种子数据可空） */
    private Long sellerId;

    /** 状态：ON_SALE在售 / SOLD已售 / OFF下架 */
    private String status;

    /** 发布时间 */
    private LocalDateTime createdAt;
}
