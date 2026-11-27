package com.mahghuuuls.materialenchanting.container;

import io.netty.buffer.ByteBuf;
import java.util.BitSet;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.fml.common.network.simpleimpl.*;

/** Search submits localized-name matches only. Confirmation identifies one offered row. */
public final class TableRequest implements IMessage {
    private int window, row, direction, revision;
    public static final int CONFIRM_BOOK = 2;
    private long ticket;
    private boolean search;
    private BitSet matches;

    public TableRequest() {}
    public static void filter(int window, BitSet matches, int revision) {
        TableRequest msg = new TableRequest();
        msg.window = window;
        msg.search = true;
        msg.revision = revision;
        msg.matches = matches;
        RecipeViewMessage.CHANNEL.sendToServer(msg);
    }

    /** Direction zero confirms. Minus/plus one only changes the previewed level. */
    public static void choose(int window, long ticket, int row, int direction) {
        TableRequest msg = new TableRequest();
        msg.window = window;
        msg.ticket = ticket;
        msg.row = row;
        msg.direction = direction;
        RecipeViewMessage.CHANNEL.sendToServer(msg);
    }

    public void toBytes(ByteBuf out) {
        out.writeInt(window).writeBoolean(search);
        if (!search) { out.writeLong(ticket).writeByte(row).writeByte(direction); return; }
        out.writeInt(revision);
        out.writeBoolean(matches != null);
        if (matches != null) out.writeBytes(matches.toByteArray());
    }

    public void fromBytes(ByteBuf in) {
        window = in.readInt();
        search = in.readBoolean();
        if (!search) { ticket = in.readLong(); row = in.readUnsignedByte(); direction = in.readByte(); return; }
        revision = in.readInt();
        if (in.readBoolean()) {
            if (in.readableBytes() > 8192) throw new IllegalArgumentException("Enchantment filter too large");
            byte[] bytes = new byte[in.readableBytes()];
            in.readBytes(bytes);
            matches = BitSet.valueOf(bytes);
        }
    }

    public static final class Handler implements IMessageHandler<TableRequest,IMessage> {
        public IMessage onMessage(TableRequest msg, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> {
                if (!(player.openContainer instanceof TableContainer) || player.openContainer.windowId != msg.window) return;
                TableContainer table = (TableContainer) player.openContainer;
                if (!table.canInteractWith(player) || !table.showsRecipes()) return;
                if (msg.search) {
                    table.searchRevision = msg.revision;
                    table.filterRecipes(msg.matches);
                }
                else if (msg.direction == -1 || msg.direction == 1) table.changeRank(msg.ticket, msg.row, msg.direction);
                else if ((msg.direction == 0 || msg.direction == CONFIRM_BOOK) && table.isEditing())
                    table.confirm(player, msg.ticket, msg.row, msg.direction == CONFIRM_BOOK);
            });
            return null;
        }
    }
}
