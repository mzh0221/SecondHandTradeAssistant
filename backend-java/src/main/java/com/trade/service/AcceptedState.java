package com.trade.service;

/**
 * 议价状态机 - 已成交终态。
 * 终态下任何操作均被拒绝。
 */
public class AcceptedState implements BargainState {

    private static final String CODE = "ACCEPTED";

    @Override
    public String code() {
        return CODE;
    }

    @Override
    public BargainState offer() {
        throw new IllegalStateException("会话已成交（ACCEPTED），不能再出价");
    }

    @Override
    public BargainState counter() {
        throw new IllegalStateException("会话已成交（ACCEPTED），不能再还价");
    }

    @Override
    public BargainState accept() {
        throw new IllegalStateException("会话已成交（ACCEPTED），无需重复确认");
    }

    @Override
    public BargainState reject() {
        throw new IllegalStateException("会话已成交（ACCEPTED），不能再拒绝");
    }
}
