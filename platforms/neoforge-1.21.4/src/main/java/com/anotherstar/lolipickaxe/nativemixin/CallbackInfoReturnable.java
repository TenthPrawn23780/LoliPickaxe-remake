package com.anotherstar.lolipickaxe.nativemixin;

/** RETURN 注入的回调信息：可改写返回值。 */
public final class CallbackInfoReturnable<T> {
    private T value;
    private boolean hasValue;
    public void setReturnValue(T value) { this.value = value; this.hasValue = true; }
    public boolean isReturnValueSet() { return hasValue; }
    public T getReturnValue() { return value; }
}
