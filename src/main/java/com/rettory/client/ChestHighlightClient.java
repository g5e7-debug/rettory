package com.rettory.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import org.joml.Matrix4f; // JOML since MC 1.19.3 (was com.mojang.math.Matrix4f)
import com.rettory.Rettory;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Клиентская логика подсветки сундуков: раз в {@link #SCAN_INTERVAL} тиков сканирует
 * загруженные чанки вокруг игрока и на этапе рендера AFTER_PARTICLES рисует золотые
 * контуры блоков сундуков с отключённым depth-тестом (подсветка сквозь стены).
 * Ловушечные сундуки ({@code TrappedChestBlockEntity} extends {@code ChestBlockEntity})
 * подсвечиваются автоматически.
 */
@Mod.EventBusSubscriber(modid = Rettory.MOD_ID, value = Dist.CLIENT)
public final class ChestHighlightClient {

    private static final int SCAN_RANGE = 48;     // радиус поиска в блоках
    private static final int SCAN_INTERVAL = 10;  // сканировать раз в N тиков
    private static final float COLOR_R = 1.0F;
    private static final float COLOR_G = 0.84F;
    private static final float COLOR_B = 0.2F;
    private static final float COLOR_A = 1.0F;

    public static final KeyMapping TOGGLE_KEY = new KeyMapping(
            "key.rettory.toggle",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_H,
            "key.categories.rettory");

    private static boolean enabled = true;
    private static int tickCounter = 0;
    private static volatile List<AABB> chestBoxes = Collections.emptyList();

    // ---------- Логика: переключение и поиск сундуков ----------

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();

        while (TOGGLE_KEY.consumeClick()) {
            enabled = !enabled;
            if (mc.player != null) {
                mc.player.displayClientMessage(Component.literal(
                        "Подсветка сундуков: " + (enabled ? "вкл" : "выкл")), true);
            }
        }

        if (!enabled || mc.level == null || mc.player == null) {
            chestBoxes = Collections.emptyList();
            return;
        }

        if (++tickCounter % SCAN_INTERVAL != 0) return;
        chestBoxes = findChests(mc.level, mc.player.position());
    }

    private static List<AABB> findChests(ClientLevel level, Vec3 center) {
        List<AABB> result = new ArrayList<>();
        int px = Mth.floor(center.x);
        int pz = Mth.floor(center.z);

        int minChunkX = (px - SCAN_RANGE) >> 4;
        int maxChunkX = (px + SCAN_RANGE) >> 4;
        int minChunkZ = (pz - SCAN_RANGE) >> 4;
        int maxChunkZ = (pz + SCAN_RANGE) >> 4;
        double maxDistSq = (double) SCAN_RANGE * SCAN_RANGE;

        for (int cx = minChunkX; cx <= maxChunkX; cx++) {
            for (int cz = minChunkZ; cz <= maxChunkZ; cz++) {
                ChunkAccess chunk = level.getChunkSource().getChunk(cx, cz, ChunkStatus.FULL, false);
                if (!(chunk instanceof LevelChunk levelChunk)) continue;

                for (BlockEntity be : levelChunk.getBlockEntities().values()) {
                    if (!(be instanceof ChestBlockEntity)) continue; // обычные и ловушечные сундуки
                    BlockPos pos = be.getBlockPos();
                    if (pos.distToCenterSqr(center.x, center.y, center.z) > maxDistSq) continue;
                    result.add(new AABB(pos));
                }
            }
        }
        return result;
    }

    // ---------- Рендер: контуры поверх стен ----------

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;

        List<AABB> boxes = chestBoxes;
        if (!enabled || boxes.isEmpty()) return;

        Vec3 cam = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        poseStack.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f matrix = poseStack.last().pose();

        BufferBuilder buffer = Tesselator.getInstance().getBuilder();

        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest(); // ключ к x-ray: линии не проверяются по глубине
        RenderSystem.lineWidth(2.0F);

        buffer.begin(VertexFormat.Mode.DEBUG_LINES, DefaultVertexFormat.POSITION_COLOR);
        for (AABB box : boxes) {
            drawBoxOutline(buffer, matrix, box.inflate(0.01));
        }
        BufferUploader.drawWithShader(buffer.end());

        RenderSystem.lineWidth(1.0F);
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
        poseStack.popPose();
    }

    private static void drawBoxOutline(BufferBuilder buf, Matrix4f m, AABB b) {
        float x0 = (float) b.minX, y0 = (float) b.minY, z0 = (float) b.minZ;
        float x1 = (float) b.maxX, y1 = (float) b.maxY, z1 = (float) b.maxZ;

        // нижнее кольцо
        line(buf, m, x0, y0, z0, x1, y0, z0);
        line(buf, m, x1, y0, z0, x1, y0, z1);
        line(buf, m, x1, y0, z1, x0, y0, z1);
        line(buf, m, x0, y0, z1, x0, y0, z0);
        // верхнее кольцо
        line(buf, m, x0, y1, z0, x1, y1, z0);
        line(buf, m, x1, y1, z0, x1, y1, z1);
        line(buf, m, x1, y1, z1, x0, y1, z1);
        line(buf, m, x0, y1, z1, x0, y1, z0);
        // вертикальные рёбра
        line(buf, m, x0, y0, z0, x0, y1, z0);
        line(buf, m, x1, y0, z0, x1, y1, z0);
        line(buf, m, x1, y0, z1, x1, y1, z1);
        line(buf, m, x0, y0, z1, x0, y1, z1);
    }

    private static void line(BufferBuilder buf, Matrix4f m,
                             float x1, float y1, float z1,
                             float x2, float y2, float z2) {
        buf.vertex(m, x1, y1, z1).color(COLOR_R, COLOR_G, COLOR_B, COLOR_A).endVertex();
        buf.vertex(m, x2, y2, z2).color(COLOR_R, COLOR_G, COLOR_B, COLOR_A).endVertex();
    }
}
