package com.cmcy.offense_armer;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;

/** 只向打开终端的玩家同步只读数据。唯一的按钮操作是将本机档案标为已读。 */
public final class TerminalMenu extends AbstractContainerMenu {
    static final int READ = 1;
    private static final int SIZE = 8;
    private final ContainerData data = new SimpleContainerData(SIZE);
    private final Player viewer;
    private final InteractionHand hand;
    private final ItemStack card;
    final boolean startInArchive;

    TerminalMenu(int id, Inventory inventory, InteractionHand hand) {
        this(id, inventory, hand, false);
    }

    TerminalMenu(int id, Inventory inventory, InteractionHand hand, boolean archive) {
        super(ModMenus.TERMINAL.get(), id);
        startInArchive = archive;
        this.viewer = inventory.player;
        this.hand = hand;
        card = hand == null ? ItemStack.EMPTY : viewer.getItemInHand(hand);
        refresh();
        addDataSlots(data);
    }

    private void refresh() {
        if (hand == null) return;
        var ability = viewer.getData(ModAttachments.NITROGEN_ABILITY.get());
        data.set(0, ability.getLevel());
        data.set(1, ability.progress().mastery());
        data.set(2, ability.progress().skills());
        data.set(3, ability.progress().archives());
        data.set(4, MemoryCardItem.data(card));
        data.set(5, ability.efficiencyPercent());
        data.set(6, ability.progress().flightBlocks());
        data.set(7, ability.getLevel()==0 && viewer.getInventory().contains(
                new ItemStack(ModItems.DEVELOPER.get())) ? 1 : 0);
    }

    int flightBlocks() { return data.get(6); }
    boolean carryingDeveloper() { return data.get(7)!=0; }
    int level() { return data.get(0); }
    int mastery() { return data.get(1); }
    int skills() { return data.get(2); }
    int archives() { return data.get(3); }
    int research() { return data.get(4); }
    int efficiency() { return data.get(5); }

    @Override
    public boolean stillValid(Player player) {
        return player == viewer && player.isAlive() && (hand == null ||
                (player.getItemInHand(hand) == card && card.is(ModItems.MEMORY_CARD.get())));
    }

    @Override
    public void broadcastChanges() {
        refresh();
        super.broadcastChanges();
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (button != READ || archives()!=0 || hand == null || !stillValid(player) || MemoryCardItem.data(card) == 0) return false;
        player.getData(ModAttachments.NITROGEN_ABILITY.get()).progress().readArchive(MemoryCardItem.data(card));
        player.sendSystemMessage(Component.translatable("terminal.offense_armer.read").withColor(0x91E7C4));
        refresh();
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }
}
