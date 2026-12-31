package com.minelittlepony.unicopia.client.render.shader;

import java.util.List;
import java.util.Map;

import com.mojang.blaze3d.buffers.GpuBuffer;

public interface RenderPassHolder {
    List<Pass> getPasses();

    interface Pass {
        String getId();

        Map<String, GpuBuffer> getUniforms();
    }
}
