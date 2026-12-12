package com.anotherstar.lolipickaxe.bridge;

/** 事件基类：提供 Forge 风格的取消与结果语义。 */
public class Event {

    public enum Result { DENY, DEFAULT, ALLOW }

    private boolean canceled;
    private Result result = Result.DEFAULT;

    public boolean isCanceled() { return canceled; }
    public void setCanceled(boolean canceled) { this.canceled = canceled; }
    public Result getResult() { return result; }
    public void setResult(Result result) { this.result = result; }
}
