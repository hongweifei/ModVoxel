package dev.modvoxel.network.protocol;

/**
 * {@code modvoxel:main} 线协议原始实现的常量，版本 2。
 */
public final class Protocol {

    /** 协议用于文档和状态握手的标识符字符串。 */
    public static final String PROTOCOL_NAME = "modvoxel:main";

    /** 当前线协议版本；版本 2 新增实体交互、载具/骑乘、交易与袭击数据包，不保留版本 1 兼容。 */
    public static final int VERSION = 2;

    /** 魔法值写在每个 {@code Hello}数据包（{@code MVNP}）的开头。 */
    public static final int MAGIC = 0x4D564E50;

    /** 一个帧正文的硬最大大小（以字节为单位）（2 MiB）。 */
    public static final int MAX_FRAME_SIZE = 2 * 1024 * 1024;

    /** 单个物品堆栈组件负载的最大字节数（256 KiB）。 */
    public static final int MAX_SLOT_COMPONENT_BYTES = 256 * 1024;

    /** 充气后一个压缩区块节有效负载的硬最大尺寸（4MiB）。 */
    public static final int MAX_CHUNK_UNCOMPRESSED = 4 * 1024 * 1024;

    /** 线路上的 {@code Hello} 用户名中的 UTF-16 个代码单元的最大数量。 */
    public static final int MAX_USERNAME_WIRE_LENGTH = 64;

    /** 服务端接受的最大语义用户名长度。 */
    public static final int MAX_USERNAME_LENGTH = 16;

    /** 聊天消息中最多 UTF-16 个代码单元。 */
    public static final int MAX_CHAT_LENGTH = 256;

    /** 服务端版本字符串中最多 UTF-16 个代码单元。 */
    public static final int MAX_VERSION_STRING_LENGTH = 64;

    /** MOTD、编辑原因或断开连接原因中最多 UTF-16 个代码单元。 */
    public static final int MAX_MOTD_LENGTH = 256;

    /** 资源位置字符串中最多 UTF-16 个代码单元。 */
    public static final int MAX_RESOURCE_LOCATION_LENGTH = 257;

    /** 线上可接受的最大绝对区块坐标。 */
    public static final int MAX_CHUNK_COORDINATE = 30_000_000;

    /** 从客户端接受的最大绝对世界方块坐标。 */
    public static final double MAX_WORLD_COORDINATE = 30_000_000.0;

    /** 内容指纹的长度（小写 SHA-256 十六进制）。 */
    public static final int CONTENT_FINGERPRINT_LENGTH = 64;

    /** 槽位服务端为每个玩家创建的库存数量（9 个热键栏 + 27 个存储空间）。 */
    public static final int PLAYER_INVENTORY_SIZE = 36;

    /** 索引 {@code 0..8} 处的快捷栏槽位数量。 */
    public static final int HOTBAR_SIZE = 9;

    /** 线上库存快照可接受的最大槽位数量。 */
    public static final int MAX_INVENTORY_SLOTS = 128;

    /** 方块编辑或容器原因中最多 UTF-16 个代码单元。 */
    public static final int MAX_EDIT_REASON_LENGTH = 256;

    /** 每个会话记住的最近方块编辑序列 ID 的最大数量。 */
    public static final int MAX_RECENT_EDIT_SEQUENCES = 1024;

    /** 玩家生存的最大生命值、食物和饱和度值。 */
    public static final double MAX_HEALTH = 20.0;
    public static final int MAX_FOOD = 20;
    public static final float MAX_SATURATION = 20.0f;
    /** 最大供气量刻（300 = 15 秒供气）。 */
    public static final int MAX_AIR_SUPPLY = 300;

    /** 设备数量槽位（{@code EquipmentSlot.values().length}）。 */
    public static final int EQUIPMENT_SLOT_COUNT = 6;

    /** 命令目录、建议和规则同步的最大条目数。 */
    public static final int MAX_COMMAND_ENTRIES = 512;
    public static final int MAX_COMMAND_SUGGESTIONS = 64;
    public static final int MAX_COMMAND_TEXT_LENGTH = 256;
    public static final int MAX_GAME_RULES = 256;
    public static final int MAX_ADVANCEMENT_ENTRIES = 4096;

    /** 线上可接受的最大容器库存槽位。 */
    public static final int MAX_CONTAINER_SLOTS = 128;

    /** 点击请求中接受的最大原始槽位索引（语义范围由服务端检查）。 */
    public static final int MAX_CONTAINER_CLICK_SLOT_WIRE = 4096;

    /** 拖拽手势一次请求中允许的最大目标槽位数量。 */
    public static final int MAX_CONTAINER_DRAG_SLOTS = 64;

    /** 客户端上最大缓存远程实体。 */
    public static final int MAX_CLIENT_ENTITIES = 4096;

    /** 实体删除原因中最多 UTF-16 个代码单元。 */
    public static final int MAX_ENTITY_REASON_LENGTH = 64;

    /** 实体更新中携带的最大物品计数。 */
    public static final int MAX_ENTITY_ITEM_COUNT = 1024;

    /** 同步到客户端的最大活动状态效果数量。 */
    public static final int MAX_PLAYER_EFFECTS = 64;

    /** 单个状态效果的最大持续刻数。 */
    public static final int MAX_EFFECT_DURATION_TICKS = 1_000_000;

    /** 状态效果最大放大器。 */
    public static final int MAX_EFFECT_AMPLIFIER = 255;

    /** 附魔台一次展示的候选附魔数量。 */
    public static final int MAX_ENCHANT_OFFERS = 3;

    /** 商人一次打开的报价数量上限。 */
    public static final int MAX_MERCHANT_OFFERS = 32;
    /** 单条报价最大使用次数。 */
    public static final int MAX_TRADE_USES = 999;
    /** 报价经验上限。 */
    public static final int MAX_TRADE_XP = 255;
    /** 单次交易某个输入堆栈的最大数量。 */
    public static final int MAX_TRADE_INPUT_COUNT = 999;
    /** 商人等级范围。 */
    public static final int MIN_MERCHANT_LEVEL = 1;
    public static final int MAX_MERCHANT_LEVEL = 5;
    /** 商人经验/声望范围。 */
    public static final int MAX_MERCHANT_XP = 100_000;
    public static final int MAX_MERCHANT_REPUTATION = 10_000;
    /** 交易/袭击状态拒绝原因的最大长度。 */
    public static final int MAX_MERCHANT_REASON_LENGTH = 256;
    /** 袭击同步快照数量上限。 */
    public static final int MAX_RAID_ENTRIES = 8;
    public static final int MAX_RAID_WAVES = 16;
    public static final double MAX_RAID_RADIUS = 256.0;

    private Protocol() {
    }
}
