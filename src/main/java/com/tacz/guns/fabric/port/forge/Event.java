package com.tacz.guns.fabric.port.forge;

/**
 * Forge 事件总线的极简替身。simplebedrockmodel 里只有若干个「监听初始化」的空事件，
 * 26.4 + Fabric 下这些事件没有对应物，保留类型只是为了让数据类仍能声明参数。
 */
public class Event {
    public interface Result {
    }
}
