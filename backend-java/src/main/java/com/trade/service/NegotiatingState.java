package com.trade.service;

/**
 * 议价状态机 - 议价中状态。
 * 此状态允许出价/还价（停留在本状态），允许接受（-> ACCEPTED）、拒绝（-> REJECTED）。
 */
public class NegotiatingState implements BargainState {

    private static final String CODE = "NEGOTIATING";

    @Override
    public String code() {
        return CODE;
    }

    @Override
    public BargainState offer() {
        // 议价中可继续出价，状态不变
        return this;
    }

    @Override
    public BargainState counter() {
        // 议价中可继续还价，状态不变
        return this;
    }

    @Override
    public BargainState accept() {
        // 买家接受出价 -> 成交
        return new AcceptedState();
    }

    @Override
    public BargainState reject() {
        // 任一方拒绝 -> 结束
        return new RejectedState();
    }
}
