package com.trade.dto;

import com.trade.entity.Item;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 主动推送的推荐项：{ item, reason }
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Recommendation {

    /** 推荐的商品 */
    private Item item;

    /** 推荐原因，如"因为您收藏过同类[数码电子]商品" */
    private String reason;
}
