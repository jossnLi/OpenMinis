package dev.aigw.core.store

/**
 * 极简键值存储。Android 侧通过加密实现接入。
 */
interface KeyValueStore {
    fun read(key: String): String?
    fun write(key: String, value: String)
    fun delete(key: String)
    /** 返回该前缀下的全部键。 */
    fun keys(prefix: String): List<String>

    /** 把尚未落盘的写入提交出去。 */
    fun flush() = Unit
}
