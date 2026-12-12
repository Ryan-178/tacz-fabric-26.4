package com.tacz.guns.client.resource.pojo;

/** <b>M5 占位类</b>：枪包元信息（作者、版本、描述），真正的字段随客户端资源加载一起迁移。 */
public class PackInfo {
    private String name = "";
    private String version = "";

    public String getName() {
        return this.name;
    }

    public String getVersion() {
        return this.version;
    }
}
