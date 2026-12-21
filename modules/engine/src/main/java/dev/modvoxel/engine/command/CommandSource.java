package dev.modvoxel.engine.command;

import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.engine.world.World;

/**
 * 命令执行者：名称、权限等级检查、所在世界/位置与反馈通道。
 */
public interface CommandSource {

    String name();

    /** 权限等级 0..4；默认普通玩家为 2，管理员/控制台为 4。 */
    boolean hasPermission(int level);

    World world();

    Vec3 position();

    /** 向该执行者发送一条反馈（success=false 时为错误样式）。 */
    void feedback(boolean success, String message);
}
