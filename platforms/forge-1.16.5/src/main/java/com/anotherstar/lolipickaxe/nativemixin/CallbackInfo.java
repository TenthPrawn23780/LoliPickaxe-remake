package com.anotherstar.lolipickaxe.nativemixin;

/** HEAD 注入的回调信息：可取消目标方法。 */
public final class CallbackInfo {
    private boolean cancelled;
    public void cancel() { cancelled = true; }
    public boolean isCancelled() { return cancelled; }
}
