package com.trade.dto;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import com.trade.entity.Item;
import lombok.Data;

/**
 * 商品详情（含价格评估）。
 * 使用 @JsonUnwrapped 将商品字段平铺到 JSON 顶层，与接口契约一致：
 * { id, name, ..., evaluation: { ... } }
 */
@Data
public class ItemDetail {

    /** 商品本体（字段平铺输出） */
    @JsonUnwrapped
    private Item item;

    /** 价格评估 */
    private Evaluation evaluation;
}
