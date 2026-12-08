package cn.cloudxmc.breweryshop.config;

/** 启动后只读的配置快照，可供各 Region 并发读取。 */
public record BridgeOptions(String hookName, int minimumQuality, int maximumQuality) { }
