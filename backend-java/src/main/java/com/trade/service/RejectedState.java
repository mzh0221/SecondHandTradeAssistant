package com.trade.service;

/**
 * 议价状态机 - 已结束终态。
 * 终态下任何操作均被拒绝。
 */
public class RejectedState implements BargainState {

    private static final String CODE = "REJECTED";

    @Override
    public String code() {
        return CODE;
    }

    @Override
    public BargainState offer() {
        throw new IllegalStateException("会话已结束（REJECTED），不能再出价");
    }

    @Override
    public BargainState counter() {
        throw new IllegalStateException("会话已结束（REJECTED），不能再还价");
    }

    @Override
    public BargainState accept() {
        throw new IllegalStateException("会话已结束（REJECTED），不能成交");
    }

    @Override
    public BargainState reject() {
        throw new IllegalStateException("会话已结束（REJECTED），无需重复拒绝");
    }
}
