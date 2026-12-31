package com.anotherstar.lolipickaxe.arch;

import java.lang.instrument.Instrumentation;

/** 动态 attach 后的 Instrumentation 桥；由临时 agent jar 的 Agent-Class 加载。 */
public final class LoliAgentBridge {
    public static volatile Instrumentation instrumentation;

    private LoliAgentBridge() {}

    public static void agentmain(String args, Instrumentation inst) {
        instrumentation = inst;
    }

    public static void premain(String args, Instrumentation inst) {
        instrumentation = inst;
    }
}
