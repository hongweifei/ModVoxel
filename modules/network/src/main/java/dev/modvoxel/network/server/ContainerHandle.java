package dev.modvoxel.network.server;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.engine.menu.WorkstationMenu;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 服务器刻线程拥有的共享工作站菜单状态。持久容器/熔炉同一位置只存在一个句柄并允许多个观众；
 * 临时工作站菜单按玩家独立创建，不进入位置共享表。
 */
final class ContainerHandle {

    final long id;
    final BlockPos position;
    final WorkstationMenu menu;
    final ResourceLocation menuType;
    final int entityId;
    final Set<ClientSession> viewers = new LinkedHashSet<>();
    long revision;
    List<ItemStack> lastSnapshot;

    ContainerHandle(long id, BlockPos position, WorkstationMenu menu, ResourceLocation menuType) {
        this(id, position, menu, menuType, -1);
    }

    ContainerHandle(
            long id, BlockPos position, WorkstationMenu menu, ResourceLocation menuType, int entityId) {
        this.id = id;
        this.position = position;
        this.menu = menu;
        this.menuType = menuType;
        this.entityId = entityId;
        this.lastSnapshot = menu.inventory().snapshot();
    }

    boolean shared() {
        return menu.persistent();
    }
}
