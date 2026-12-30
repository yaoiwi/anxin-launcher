package io.github.yaoiwi.anxinlauncher

import org.json.JSONArray
import org.json.JSONObject

/** 安心桌面的本地配置模型，以 JSON 存本机文件并随备份导出/导入。 只保留长辈桌面实际使用的字段；早期防护版的未知字段在读取时安全忽略，老备份照常可导入。 */
data class Config(
    /** 磁贴 key：普通应用包名或 ElderGuard 的 @action 前缀标识；顺序即桌面展示顺序 */
    var elderTiles: MutableList<String> = ElderGuard.DEFAULT_TILES.toMutableList(),
    /** 磁贴 key -> 自定义显示名 */
    var elderTileLabels: MutableMap<String, String> = mutableMapOf(),
    /** 磁贴 key -> 自定义色板序号（0..7） */
    var elderTileColors: MutableMap<String, Int> = mutableMapOf(),
    /** 紧急信息卡（住址/血型/病史/过敏），纯本地 */
    var elderInfoCard: ElderInfoCard = ElderInfoCard(),
) {
    fun toJson(): JSONObject =
        JSONObject().apply {
            put("v", CONFIG_VERSION)
            put("elderTiles", JSONArray(elderTiles))
            put(
                "elderTileLabels",
                JSONObject().apply { elderTileLabels.forEach { (k, v) -> put(k, v) } },
            )
            put(
                "elderTileColors",
                JSONObject().apply { elderTileColors.forEach { (k, v) -> put(k, v) } },
            )
            put("elderInfoCard", ElderInfoCards.toJson(elderInfoCard))
        }

    companion object {
        const val CONFIG_VERSION = 12
        const val THEME_HYPER = "hyper"
        const val THEME_MD3 = "md3"

        fun fromJson(s: String): Config = fromJson(JSONObject(s))

        fun fromJson(o: JSONObject): Config {
            val c = Config()
            // 缺字段 / 显式空数组均回落默认常用项，避免桌面变空白
            if (o.has("elderTiles")) {
                val arr = o.optJSONArray("elderTiles")
                val list = mutableListOf<String>()
                if (arr != null)
                    for (i in 0 until arr.length()) {
                        val k = arr.optString(i).trim()
                        if (k.isNotEmpty() && k !in list) list.add(k)
                    }
                c.elderTiles =
                    if (list.isEmpty()) ElderGuard.DEFAULT_TILES.toMutableList() else list
            }
            o.optJSONObject("elderTileLabels")?.let { obj ->
                val map = mutableMapOf<String, String>()
                obj.keys().forEach { key ->
                    if (key.isNotBlank()) {
                        val label = ElderGuard.sanitizeTileLabel(obj.optString(key, ""))
                        if (label.isNotEmpty()) map[key] = label
                    }
                }
                c.elderTileLabels = map
            }
            o.optJSONObject("elderTileColors")?.let { obj ->
                val map = mutableMapOf<String, Int>()
                obj.keys().forEach { key ->
                    if (key.isNotBlank()) {
                        val idx = obj.optInt(key, -1)
                        if (idx in 0..7) map[key] = idx
                    }
                }
                c.elderTileColors = map
            }
            c.elderInfoCard = ElderInfoCards.fromJson(o.optJSONObject("elderInfoCard"))
            return c
        }
    }
}
