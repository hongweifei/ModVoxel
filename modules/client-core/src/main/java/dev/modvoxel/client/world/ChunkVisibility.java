package dev.modvoxel.client.world;

import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.client.render.ClientRenderDevice;
import dev.modvoxel.render.scene.Frustum;

/** 无分配视锥体可见性列表和确定性半透明绘制顺序。 */
final class ChunkVisibility {

    private final ChunkRenderer.Entry[] opaqueVisible;
    private final ChunkRenderer.Entry[] translucentVisible;
    private final ChunkRenderer.Entry[] translucentScratch;
    private final ChunkRenderer.Entry[] translucentSortScratch;
    private int opaqueVisibleCount;
    private int translucentVisibleCount;
    private long visibleStamp;
    private int visibleTriangles;
    private double sortCameraX;
    private double sortCameraZ;

    ChunkVisibility(int capacity) {
        this.opaqueVisible = new ChunkRenderer.Entry[capacity];
        this.translucentVisible = new ChunkRenderer.Entry[capacity];
        this.translucentScratch = new ChunkRenderer.Entry[capacity];
        this.translucentSortScratch = new ChunkRenderer.Entry[capacity];
    }

    /**
     * 半透明几何体从后到前的区块顺序：较远的区块首先居中，具有确定性（chunkX，chunkZ）平局，因此等距离区块永远不会在帧之间交换。
     */
    static int compareTranslucent(
            double firstCenterX, double firstCenterZ, int firstChunkX, int firstChunkZ,
            double secondCenterX, double secondCenterZ, int secondChunkX, int secondChunkZ,
            double cameraX, double cameraZ) {
        double firstDx = firstCenterX - cameraX;
        double firstDz = firstCenterZ - cameraZ;
        double secondDx = secondCenterX - cameraX;
        double secondDz = secondCenterZ - cameraZ;
        int distanceOrder = Double.compare(
                secondDx * secondDx + secondDz * secondDz,
                firstDx * firstDx + firstDz * firstDz);
        if (distanceOrder != 0) {
            return distanceOrder;
        }
        int xOrder = Integer.compare(firstChunkX, secondChunkX);
        if (xOrder != 0) {
            return xOrder;
        }
        return Integer.compare(firstChunkZ, secondChunkZ);
    }

    void update(ChunkRenderer.Entry[] grid, Frustum frustum, Vec3 cameraPosition) {
        long stamp = ++visibleStamp;
        int opaqueCount = 0;
        int translucentCount = 0;
        visibleTriangles = 0;
        for (ChunkRenderer.Entry entry : grid) {
            if (entry == null || !frustum.intersects(entry.bounds)) {
                continue;
            }
            if (entry.opaque != null) {
                opaqueVisible[opaqueCount++] = entry;
                visibleTriangles += entry.opaque.indexCount() / 3;
            }
            if (entry.translucent != null) {
                entry.visibleStamp = stamp;
                translucentScratch[translucentCount++] = entry;
                visibleTriangles += entry.translucent.indexCount() / 3;
            }
        }
        opaqueVisibleCount = opaqueCount;
        boolean sameCamera = sortCameraX == cameraPosition.x() && sortCameraZ == cameraPosition.z();
        boolean sameMembership = translucentCount == translucentVisibleCount;
        if (sameMembership) {
            for (int index = 0; index < translucentCount; index++) {
                if (translucentVisible[index].visibleStamp != stamp) {
                    sameMembership = false;
                    break;
                }
            }
        }
        if (!sameMembership) {
            translucentVisibleCount = translucentCount;
            System.arraycopy(translucentScratch, 0, translucentVisible, 0, translucentCount);
            sortCameraX = cameraPosition.x();
            sortCameraZ = cameraPosition.z();
            sortTranslucent();
        } else if (!sameCamera) {
            sortCameraX = cameraPosition.x();
            sortCameraZ = cameraPosition.z();
            sortTranslucent();
        }
    }

    private void sortTranslucent() {
        int count = translucentVisibleCount;
        ChunkRenderer.Entry[] source = translucentVisible;
        ChunkRenderer.Entry[] scratch = translucentSortScratch;
        for (int width = 1; width < count; width <<= 1) {
            for (int left = 0; left < count; left += width << 1) {
                int mid = Math.min(left + width, count);
                int right = Math.min(left + (width << 1), count);
                int firstIndex = left;
                int secondIndex = mid;
                int target = left;
                while (firstIndex < mid && secondIndex < right) {
                    ChunkRenderer.Entry first = source[firstIndex];
                    ChunkRenderer.Entry second = source[secondIndex];
                    if (compareEntries(first, second) <= 0) {
                        scratch[target++] = first;
                        firstIndex++;
                    } else {
                        scratch[target++] = second;
                        secondIndex++;
                    }
                }
                while (firstIndex < mid) {
                    scratch[target++] = source[firstIndex++];
                }
                while (secondIndex < right) {
                    scratch[target++] = source[secondIndex++];
                }
            }
            System.arraycopy(scratch, 0, source, 0, count);
        }
    }

    private int compareEntries(ChunkRenderer.Entry first, ChunkRenderer.Entry second) {
        return compareTranslucent(
                first.centerX(), first.centerZ(), first.chunkX, first.chunkZ,
                second.centerX(), second.centerZ(), second.chunkX, second.chunkZ,
                sortCameraX, sortCameraZ);
    }

    void renderOpaque(ClientRenderDevice.FrameSession session) {
        for (int index = 0; index < opaqueVisibleCount; index++) {
            session.drawOpaque(opaqueVisible[index].opaque);
        }
    }

    void renderTranslucent(ClientRenderDevice.FrameSession session) {
        for (int index = 0; index < translucentVisibleCount; index++) {
            session.drawTranslucent(translucentVisible[index].translucent);
        }
    }

    int visibleChunkCount() {
        return opaqueVisibleCount + translucentVisibleCount;
    }

    int visibleTriangles() {
        return visibleTriangles;
    }

    void clear() {
        opaqueVisibleCount = 0;
        translucentVisibleCount = 0;
    }
}
