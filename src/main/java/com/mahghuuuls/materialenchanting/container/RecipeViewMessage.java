package com.mahghuuuls.materialenchanting.container;

import com.mahghuuuls.materialenchanting.MaterialEnchantingMod;
import com.mahghuuuls.materialenchanting.Tags;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.*;
import net.minecraftforge.fml.relauncher.Side;

/** Server to viewer only. Page headers are followed by bounded blocks of ingredient lines. */
public final class RecipeViewMessage implements IMessage {
    static final SimpleNetworkWrapper CHANNEL = NetworkRegistry.INSTANCE.newSimpleChannel(Tags.MOD_ID);
    private int window;
    private NBTTagCompound data;

    public RecipeViewMessage() {}

    public static void register() {
        CHANNEL.registerMessage(TableRequest.Handler.class, TableRequest.class, 1, Side.SERVER);
        CHANNEL.registerMessage(Handler.class, RecipeViewMessage.class, 0, Side.CLIENT);
    }

    static void send(EntityPlayerMP player, int window, NBTTagCompound data) {
        RecipeViewMessage message = new RecipeViewMessage();
        message.window = window;
        if (!(player.openContainer instanceof TableContainer) || player.openContainer.windowId != window) return;
        TableContainer table = (TableContainer) player.openContainer;
        data.setInteger("view", table.view());
        data.setInteger("searchRevision", table.searchRevision);
        message.data = data;
        CHANNEL.sendTo(message, player);
    }

    public void toBytes(ByteBuf out) {
        out.writeInt(window);
        ByteBufUtils.writeTag(out, data);
    }

    public void fromBytes(ByteBuf in) {
        window = in.readInt();
        data = ByteBufUtils.readTag(in);
    }

    public static final class Handler implements IMessageHandler<RecipeViewMessage, IMessage> {
        public IMessage onMessage(RecipeViewMessage message, MessageContext context) {
            MaterialEnchantingMod.gui.receiveRecipeView(message.window, message.data);
            return null;
        }
    }
}
