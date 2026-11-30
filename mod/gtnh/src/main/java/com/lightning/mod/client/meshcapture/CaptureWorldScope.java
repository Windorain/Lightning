package com.lightning.mod.client.meshcapture;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import net.minecraft.world.World;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * 网格捕获「在哪个世界里渲染」的唯一回答点。
 *
 * <p>
 * 缺省是活动客户端世界 {@code Minecraft.theWorld}（既有行为）。调用方可以改为提供一个<b>隔离世界</b>：
 * 一个只为本次捕获搭建、用完即弃的 {@link World}（例如其他模组在内存里搭好的结构快照）。隔离世界与活动世界有两点不同：
 * <ul>
 * <li>它没有区块，不做区块加载检查；</li>
 * <li>它的 TileEntity 本来就是可丢弃的，捕获直接使用，不再按扫描 NBT 另造副本——调用方在这些实例上做过的
 * 渲染前准备（例如只存在于客户端内存、不进 NBT 的状态）因此得以保留。</li>
 * </ul>
 *
 * <p>
 * 只在客户端渲染线程使用。
 */
@SideOnly(Side.CLIENT)
public final class CaptureWorldScope {

    private static World isolated;

    private CaptureWorldScope() {}

    /** 本次捕获应当渲染的世界；没有隔离作用域时即 {@code Minecraft.theWorld}（可能为 null）。 */
    public static World current() {
        return isolated != null ? isolated : Minecraft.getMinecraft().theWorld;
    }

    /** 当前是否处于隔离世界作用域。 */
    public static boolean isIsolated() {
        return isolated != null;
    }

    /** 抛出受检异常的动作。 */
    interface Action {

        void run() throws Exception;
    }

    /**
     * 在隔离世界里执行一个捕获动作。结束（含异常）时还原作用域，并把 TESR 分派器绑定的世界还原到进入前的值，
     * 使分派器不会继续持有这个用完即弃的世界。不允许嵌套。
     */
    static void runIsolated(World world, Action action) throws Exception {
        if (world == null) {
            throw new IllegalArgumentException("capture world must not be null");
        }
        if (isolated != null) {
            throw new IllegalStateException("an isolated capture is already running");
        }
        World dispatcherWorld = TileEntityRendererDispatcher.instance.field_147550_f;
        isolated = world;
        try {
            action.run();
        } finally {
            isolated = null;
            TileEntityRendererDispatcher.instance.func_147543_a(dispatcherWorld);
        }
    }
}
