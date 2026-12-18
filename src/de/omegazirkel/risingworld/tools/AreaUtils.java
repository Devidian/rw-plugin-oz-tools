package de.omegazirkel.risingworld.tools;

import java.util.List;

import net.risingworld.api.Server;
import net.risingworld.api.objects.Area;
import net.risingworld.api.utils.Vector3i;

public class AreaUtils {
    /**
     * Converts a chunk coordinate into an Area
     */
    public static Area getVirtualAreaFromChunkVector(Vector3i chunkPosition) {
        return chunksToArea(List.of(chunkPosition));
    }

    /**
     * transform list of chunks into area
     * 
     * @param chunks
     * @return
     */
    public static Area chunksToArea(List<Vector3i> chunks) {
        Vector3i start = chunks.get(0).copy();
        Vector3i end = chunks.get(0).copy();

        Boolean negX = false;
        Boolean negZ = false;
        Boolean negY = false;
        // check if any x/z is negative
        for (Vector3i chunk : chunks) {
            if (chunk.x < 0)
                negX = true;
            if (chunk.z < 0)
                negZ = true;
            if (chunk.y < 0)
                negY = true;
        }

        if (chunks.size() > 1)
            for (Vector3i chunk : chunks) {
                // X
                if (!negX) {
                    if (chunk.x < start.x)
                        start.x = chunk.x;
                    if (chunk.x > end.x)
                        end.x = chunk.x;
                } else {
                    if (chunk.x > start.x)
                        start.x = chunk.x;
                    if (chunk.x < end.x)
                        end.x = chunk.x;
                }
                // Z
                if (!negZ) {
                    if (chunk.z < start.z)
                        start.z = chunk.z;
                    if (chunk.z > end.z)
                        end.z = chunk.z;
                } else {
                    if (chunk.z > start.z)
                        start.z = chunk.z;
                    if (chunk.z < end.z)
                        end.z = chunk.z;
                }
                if (!negY) {
                    // Y
                    if (chunk.y < start.y)
                        start.y = chunk.y;
                    if (chunk.y > end.y)
                        end.y = chunk.y;
                } else {
                    if (chunk.y > start.y)
                        start.y = chunk.y;
                    if (chunk.y < end.y)
                        end.y = chunk.y;
                }
            }
        double border = 0.01;
        double startX = negX ? (start.x + 1.0) * 32 - border : start.x * 32.0;
        double startZ = negZ ? (start.z + 1.0) * 32 - border : start.z * 32.0;
        double startY = negY ? (start.y + 1.0) * 64 - border : start.y * 64.0;
        double endX = negX ? end.x * 32.0 + border : (end.x + 1.0) * 32 - border;
        double endZ = negZ ? end.z * 32.0 + border : (end.z + 1.0) * 32 - border;
        double endY = negY ? end.y * 64.0 + border : (end.y + 1.0) * 64 - border;
        return new Area(startX, startY, startZ, endX, endY, endZ);
    }

    /*
     * Check if an area (virtual area) intersects with an existing area and return the existing area or null
     */
    public static Area isAreaIntersecting(Area area) {
        for (Area a : Server.getAllAreas()) {
            if (a != null && a.intersects(area)) {
                return a;
            }
        }
        return null;
    }
}
