package com.trade.service;

/**
 * 议价状态机 - 状态接口（状态模式）。
 * <p>
 * 状态流转：NEGOTIATING(议价中) --accept--> ACCEPTED(成交)
 *                    NEGOTIATING --reject--> REJECTED(结束)
 * 处于 ACCEPTED / REJECTED 终态后，任何出价/还价/接受/拒绝操作均抛出异常。
 */
public interface BargainState {

    /** 状态编码：NEGOTIATING / ACCEPTED / REJECTED */
    String code();

    /** 买家出价：仅 NEGOTIATING 允许，返回下一状态 */
    BargainState offer();

    /** 卖家还价：仅 NEGOTIATING 允许，返回下一状态 */
    BargainState counter();

    /** 买家接受（成交）：NEGOTIATING -> ACCEPTED */
    BargainState accept();

    /** 任一方拒绝：NEGOTIATING -> REJECTED */
    BargainState reject();
}
